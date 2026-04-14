package com.melanin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.melanin.common.enums.ErrorCode;
import com.melanin.exception.BusinessException;
import com.melanin.mapper.DetectionFeedbackMapper;
import com.melanin.mapper.DetectionRecordMapper;
import com.melanin.model.dto.DetectionRecordDto;
import com.melanin.model.dto.MelanomaResultDto;
import com.melanin.model.entity.DetectionRecord;
import com.melanin.model.entity.MedicalRecord;
import com.melanin.service.DetectionRecordService;
import com.melanin.service.MedicalRecordService;
import com.melanin.service.MelanomaInferenceService;
import com.melanin.service.UserService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class DetectionRecordServiceImpl extends ServiceImpl<DetectionRecordMapper, DetectionRecord> implements DetectionRecordService {

    @Resource
    private UserService userService;

    @Resource
    private MedicalRecordService medicalRecordService;

    @Resource
    private MelanomaInferenceService melanomaInferenceService;

    @Resource
    private DetectionFeedbackMapper detectionFeedbackMapper;

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    @Override
    public DetectionRecordDto analyzeAndSave(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "请上传皮肤患处图片");
        }
        Long userId = userService.getCurrentUserId();
        Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(dir);
            String name = UUID.randomUUID() + "_" + StringUtils.defaultString(file.getOriginalFilename(), "image.jpg");
            Path target = dir.resolve(name);
            file.transferTo(target.toFile());
            String publicUrl = "/uploads/" + name;
            MelanomaResultDto aiResult = melanomaInferenceService.analyzeImage(target.toAbsolutePath().toString());
            if (!aiResult.isSuccess()) {
                try {
                    Files.deleteIfExists(target);
                } catch (IOException ignored) {
                    // 忽略清理失败
                }
                throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                        "AI 分析失败，请确认 Python 算法服务已启动且可访问（端口与 melanoma-api.base-url 一致）");
            }
            String aiText = buildAiResultText(aiResult);

            DetectionRecord dr = new DetectionRecord();
            dr.setUserId(userId);
            dr.setImageUrl(publicUrl);
            dr.setAiResult(aiText);
            dr.setStatus(0);
            save(dr);

            MedicalRecord mr = new MedicalRecord();
            mr.setUserId(userId);
            mr.setDetectionId(dr.getId());
            mr.setDoctorAdvice(null);
            medicalRecordService.save(mr);

            DetectionRecordDto dto = toDto(dr);
            fillAnalyzeExtras(dto, aiResult);
            return dto;
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "保存图片失败");
        }
    }

    @Override
    public Page<DetectionRecordDto> getUserHistory(Integer page, Integer pageSize) {
        Long userId = userService.getCurrentUserId();
        return getPatientHistory(userId, page, pageSize);
    }

    @Override
    public DetectionRecordDto getDetailById(Long id) {
        DetectionRecord dr = getById(id);
        if (dr == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "记录不存在");
        }
        if (!dr.getUserId().equals(userService.getCurrentUserId())) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "无权查看该记录");
        }
        return toDto(dr);
    }

    @Override
    public Page<DetectionRecordDto> getPatientHistory(Long userId, Integer page, Integer pageSize) {
        Page<DetectionRecord> p = new Page<>(page, pageSize);
        LambdaQueryWrapper<DetectionRecord> w = new LambdaQueryWrapper<>();
        w.eq(DetectionRecord::getUserId, userId).orderByDesc(DetectionRecord::getCreateTime);
        Page<DetectionRecord> rec = page(p, w);
        Page<DetectionRecordDto> dtoPage = new Page<>(rec.getCurrent(), rec.getSize(), rec.getTotal());
        List<DetectionRecordDto> list = new ArrayList<>();
        for (DetectionRecord r : rec.getRecords()) {
            list.add(toDto(r));
        }
        dtoPage.setRecords(list);
        return dtoPage;
    }

    @Override
    public List<DetectionRecordDto> getAllRecordsByUserId(Long userId) {
        LambdaQueryWrapper<DetectionRecord> w = new LambdaQueryWrapper<>();
        w.eq(DetectionRecord::getUserId, userId).orderByAsc(DetectionRecord::getCreateTime);
        List<DetectionRecord> recs = list(w);
        return recs.stream().map(this::toDto).collect(Collectors.toList());
    }

    private DetectionRecordDto toDto(DetectionRecord r) {
        DetectionRecordDto d = new DetectionRecordDto();
        BeanUtils.copyProperties(r, d);
        Long uid = userService.getCurrentUserId();
        if (uid != null) {
            LambdaQueryWrapper<com.melanin.model.entity.DetectionFeedback> w =
                new LambdaQueryWrapper<>();
            w.eq(com.melanin.model.entity.DetectionFeedback::getDetectionId, r.getId())
             .eq(com.melanin.model.entity.DetectionFeedback::getUserId, uid);
            com.melanin.model.entity.DetectionFeedback fb = detectionFeedbackMapper.selectOne(w);
            d.setHasFeedback(fb != null);
            d.setFeedbackVote(fb != null ? fb.getVote() : null);
        } else {
            d.setHasFeedback(false);
            d.setFeedbackVote(null);
        }
        return d;
    }

    private static String buildAiResultText(MelanomaResultDto ai) {
        String cn = ai.getClassNameCn();
        if (cn == null || cn.isEmpty()) {
            String en = ai.getClassName();
            if (en != null && en.equalsIgnoreCase("malignant")) {
                cn = "恶性";
            } else if (en != null && en.equalsIgnoreCase("benign")) {
                cn = "良性";
            } else {
                cn = "未知";
            }
        }
        double conf = ai.getConfidence();
        if (conf <= 0 && ai.getProbMalignant() > 0) {
            String en = ai.getClassName();
            if (en != null && en.equalsIgnoreCase("malignant")) {
                conf = ai.getProbMalignant();
            } else {
                conf = ai.getProbBenign();
            }
        }
        return cn + " (" + String.format("%.2f", conf * 100) + "%)";
    }

    private static void fillAnalyzeExtras(DetectionRecordDto d, MelanomaResultDto ai) {
        d.setClassName(ai.getClassName());
        d.setClassNameCn(ai.getClassNameCn());
        d.setConfidence(ai.getConfidence());
        d.setProbMalignant(ai.getProbMalignant());
        d.setProbBenign(ai.getProbBenign());
    }
}
