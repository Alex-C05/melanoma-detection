package com.melanin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.melanin.common.enums.ErrorCode;
import com.melanin.exception.BusinessException;
import com.melanin.mapper.FeedbackMapper;
import com.melanin.model.dto.FeedbackDto;
import com.melanin.model.entity.Feedback;
import com.melanin.service.FeedbackService;
import com.melanin.service.UserService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

@Service
public class FeedbackServiceImpl extends ServiceImpl<FeedbackMapper, Feedback> implements FeedbackService {

    @Resource
    private UserService userService;

    @Override
    public Long submit(FeedbackDto dto) {
        Feedback f = new Feedback();
        f.setUserId(userService.getCurrentUserId());
        f.setContent(dto.getContent());
        f.setImageUrl(dto.getImageUrl());
        f.setStatus(0);
        save(f);
        return f.getId();
    }

    @Override
    public Page<FeedbackDto> getUserFeedback(Integer page, Integer size) {
        Long uid = userService.getCurrentUserId();
        Page<Feedback> p = new Page<>(page, size);
        LambdaQueryWrapper<Feedback> w = new LambdaQueryWrapper<>();
        w.eq(Feedback::getUserId, uid).orderByDesc(Feedback::getCreateTime);
        Page<Feedback> rec = page(p, w);
        return toDtoPage(rec);
    }

    @Override
    public Page<FeedbackDto> getPendingFeedback(Integer page, Integer size) {
        Page<Feedback> p = new Page<>(page, size);
        LambdaQueryWrapper<Feedback> w = new LambdaQueryWrapper<>();
        w.eq(Feedback::getStatus, 0).orderByAsc(Feedback::getCreateTime);
        Page<Feedback> rec = page(p, w);
        return toDtoPage(rec);
    }

    @Override
    public Page<FeedbackDto> getAllFeedback(Integer page, Integer size) {
        Page<Feedback> p = new Page<>(page, size);
        LambdaQueryWrapper<Feedback> w = new LambdaQueryWrapper<>();
        w.orderByDesc(Feedback::getCreateTime);
        Page<Feedback> rec = page(p, w);
        return toDtoPage(rec);
    }

    @Override
    public void reply(Long id, String reply) {
        if (StringUtils.isBlank(reply)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "回复内容不能为空");
        }
        Feedback f = getById(id);
        if (f == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "反馈不存在");
        }
        f.setReply(reply);
        f.setStatus(1);
        updateById(f);
    }

    private Page<FeedbackDto> toDtoPage(Page<Feedback> rec) {
        Page<FeedbackDto> dtoPage = new Page<>(rec.getCurrent(), rec.getSize(), rec.getTotal());
        List<FeedbackDto> list = new ArrayList<>();
        for (Feedback f : rec.getRecords()) {
            FeedbackDto d = new FeedbackDto();
            BeanUtils.copyProperties(f, d);
            list.add(d);
        }
        dtoPage.setRecords(list);
        return dtoPage;
    }
}
