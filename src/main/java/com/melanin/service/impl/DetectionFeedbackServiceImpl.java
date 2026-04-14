package com.melanin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.melanin.common.enums.ErrorCode;
import com.melanin.exception.BusinessException;
import com.melanin.mapper.DetectionFeedbackMapper;
import com.melanin.mapper.DetectionRecordMapper;
import com.melanin.model.dto.DetectionFeedbackDto;
import com.melanin.model.entity.DetectionFeedback;
import com.melanin.model.entity.DetectionRecord;
import com.melanin.service.DetectionFeedbackService;
import com.melanin.service.UserService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;

@Service
public class DetectionFeedbackServiceImpl implements DetectionFeedbackService {

    @Resource
    private DetectionFeedbackMapper detectionFeedbackMapper;

    @Resource
    private DetectionRecordMapper detectionRecordMapper;

    @Resource
    private UserService userService;

    @Override
    public Long submit(DetectionFeedbackDto dto) {
        if (dto.getDetectionId() == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "检测记录ID不能为空");
        }
        if (dto.getVote() == null || (dto.getVote() != 1 && dto.getVote() != 0)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "投票类型只能是1(点赞)或0(点叉)");
        }
        DetectionRecord record = detectionRecordMapper.selectById(dto.getDetectionId());
        if (record == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "检测记录不存在");
        }
        if (!record.getUserId().equals(userService.getCurrentUserId())) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "无权对该记录提交反馈");
        }
        LambdaQueryWrapper<DetectionFeedback> w = new LambdaQueryWrapper<>();
        w.eq(DetectionFeedback::getDetectionId, dto.getDetectionId())
         .eq(DetectionFeedback::getUserId, userService.getCurrentUserId());
        DetectionFeedback existing = detectionFeedbackMapper.selectOne(w);
        if (existing != null) {
            existing.setVote(dto.getVote());
            existing.setComment(dto.getComment());
            detectionFeedbackMapper.updateById(existing);
            return existing.getId();
        }

        DetectionFeedback fb = new DetectionFeedback();
        fb.setDetectionId(dto.getDetectionId());
        fb.setUserId(userService.getCurrentUserId());
        fb.setVote(dto.getVote());
        fb.setComment(dto.getComment());
        detectionFeedbackMapper.insert(fb);
        return fb.getId();
    }

    @Override
    public DetectionFeedbackDto getByDetectionId(Long detectionId) {
        Long userId = userService.getCurrentUserId();
        LambdaQueryWrapper<DetectionFeedback> w = new LambdaQueryWrapper<>();
        w.eq(DetectionFeedback::getDetectionId, detectionId)
         .eq(DetectionFeedback::getUserId, userId);
        DetectionFeedback fb = detectionFeedbackMapper.selectOne(w);
        if (fb == null) return null;
        DetectionFeedbackDto dto = new DetectionFeedbackDto();
        BeanUtils.copyProperties(fb, dto);
        return dto;
    }
}