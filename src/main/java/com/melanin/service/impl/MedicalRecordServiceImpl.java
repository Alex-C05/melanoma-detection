package com.melanin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.melanin.common.enums.ErrorCode;
import com.melanin.exception.BusinessException;
import com.melanin.mapper.DetectionFeedbackMapper;
import com.melanin.mapper.MedicalRecordMapper;
import com.melanin.mapper.UserMapper;
import com.melanin.model.dto.MedicalRecordDto;
import com.melanin.model.entity.DetectionFeedback;
import com.melanin.model.entity.DetectionRecord;
import com.melanin.model.entity.MedicalRecord;
import com.melanin.service.DetectionRecordService;
import com.melanin.service.MedicalRecordService;
import com.melanin.service.UserService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

@Service
public class MedicalRecordServiceImpl extends ServiceImpl<MedicalRecordMapper, MedicalRecord> implements MedicalRecordService {

    @Resource
    private UserService userService;

    @Resource
    private UserMapper userMapper;

    @Resource
    private DetectionFeedbackMapper detectionFeedbackMapper;

    @Lazy
    @Autowired
    private DetectionRecordService detectionRecordService;

    @Override
    public Page<MedicalRecordDto> getPatientRecords(Integer page, Integer size, Long userId) {
        Page<MedicalRecord> p = new Page<>(page, size);
        LambdaQueryWrapper<MedicalRecord> w = new LambdaQueryWrapper<>();
        if (userId != null) {
            w.eq(MedicalRecord::getUserId, userId);
        }
        w.orderByDesc(MedicalRecord::getCreateTime);
        Page<MedicalRecord> rec = page(p, w);
        return toDtoPage(rec);
    }

    @Override
    public Page<MedicalRecordDto> listMine(Integer page, Integer size) {
        Long uid = userService.getCurrentUserId();
        Page<MedicalRecord> p = new Page<>(page, size);
        LambdaQueryWrapper<MedicalRecord> w = new LambdaQueryWrapper<>();
        w.eq(MedicalRecord::getUserId, uid).orderByDesc(MedicalRecord::getCreateTime);
        return toDtoPage(page(p, w));
    }

    @Override
    public void addDoctorAdvice(Long recordId, String advice) {
        if (StringUtils.isBlank(advice)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "建议内容不能为空");
        }
        MedicalRecord record = getById(recordId);
        if (record == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "病历不存在");
        }
        record.setDoctorAdvice(advice);
        updateById(record);
        if (record.getDetectionId() != null) {
            DetectionRecord dr = detectionRecordService.getById(record.getDetectionId());
            if (dr != null) {
                dr.setDoctorAdvice(advice);
                dr.setStatus(1);
                detectionRecordService.updateById(dr);
            }
        }
    }

    private Page<MedicalRecordDto> toDtoPage(Page<MedicalRecord> rec) {
        Page<MedicalRecordDto> dtoPage = new Page<>(rec.getCurrent(), rec.getSize(), rec.getTotal());
        List<MedicalRecordDto> list = new ArrayList<>();
        for (MedicalRecord r : rec.getRecords()) {
            MedicalRecordDto d = toDto(r);
            list.add(d);
        }
        dtoPage.setRecords(list);
        return dtoPage;
    }

    private MedicalRecordDto toDto(MedicalRecord r) {
        MedicalRecordDto d = new MedicalRecordDto();
        BeanUtils.copyProperties(r, d);
        com.melanin.model.entity.User u = userMapper.getUserInfo(r.getUserId());
        if (u != null) {
            d.setUserName(u.getUserName());
        }

        if (r.getDetectionId() != null) {
            DetectionRecord dr = detectionRecordService.getById(r.getDetectionId());
            if (dr != null) {
                d.setAiResult(dr.getAiResult());
                d.setImageUrl(dr.getImageUrl());
                d.setDetectionCreateTime(dr.getCreateTime());
                DetectionFeedback fb = detectionFeedbackMapper.selectByDetectionId(r.getDetectionId());
                d.setHasFeedback(fb != null);
                d.setFeedbackVote(fb != null ? fb.getVote() : null);
            }
        }
        return d;
    }
}
