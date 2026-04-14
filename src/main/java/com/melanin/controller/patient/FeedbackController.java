package com.melanin.controller.patient;
//问题反馈接口

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.melanin.common.BaseResponse;
import com.melanin.common.ResultUtils;
import com.melanin.model.dto.FeedbackDto;
import com.melanin.service.FeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

/**
 * 问题反馈接口（患者端）
 */
@RestController
@RequestMapping("/feedback")
@Slf4j
public class FeedbackController {

    @Resource
    private FeedbackService feedbackService;

    /**
     * 提交问题反馈（支持文字+图片）
     */
    @PostMapping("/submit")
    @Operation(summary = "提交反馈")
    public BaseResponse<Long> submitFeedback(@RequestBody FeedbackDto feedbackDto) {
        Long id = feedbackService.submit(feedbackDto);
        return ResultUtils.success(id);
    }

    /**
     * 查询用户自己的反馈记录
     */
    @GetMapping("/list")
    @Operation(summary = "查询我的反馈")
    public BaseResponse<Page<FeedbackDto>> getMyFeedback(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<FeedbackDto> pageInfo = feedbackService.getUserFeedback(page, pageSize);
        return ResultUtils.success(pageInfo);
    }
}