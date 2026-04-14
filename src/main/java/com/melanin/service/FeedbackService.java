package com.melanin.service;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.melanin.model.dto.FeedbackDto;
import com.melanin.model.entity.Feedback;

public interface FeedbackService extends IService<Feedback> {
    Long submit(FeedbackDto dto);
    Page<FeedbackDto> getUserFeedback(Integer page, Integer size);
    Page<FeedbackDto> getPendingFeedback(Integer page, Integer size);
    Page<FeedbackDto> getAllFeedback(Integer page, Integer size);
    void reply(Long id, String reply);
}
