package com.melanin.controller.mainsystem;
//问题反馈接口（仅管理端）

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.melanin.common.BaseResponse;
import com.melanin.common.ResultUtils;
import com.melanin.model.dto.FeedbackDto;
import com.melanin.service.FeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.Map;

/**
 * 管理端反馈处理接口（仅管理员可访问）
 */
@RestController
@RequestMapping("/admin/feedback")
@Slf4j
@PreAuthorize("hasRole('ADMIN')")
public class AdminFeedbackController {

    @Resource
    private FeedbackService feedbackService;

    /**
     * 查询所有待处理反馈
     */
    @GetMapping("/list")
    @Operation(summary = "查询待处理反馈")
    public BaseResponse<Page<FeedbackDto>> getPendingFeedback(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<FeedbackDto> pageInfo = feedbackService.getPendingFeedback(page, pageSize);
        return ResultUtils.success(pageInfo);
    }

    /**
     * 查询所有反馈（管理员查看完整列表，含已回复）
     */
    @GetMapping("/all")
    @Operation(summary = "查询所有反馈")
    public BaseResponse<Page<FeedbackDto>> getAllFeedback(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<FeedbackDto> pageInfo = feedbackService.getAllFeedback(page, pageSize);
        return ResultUtils.success(pageInfo);
    }

    /**
     * 回复用户反馈
     */
    @PostMapping("/{id}/reply")
    @Operation(summary = "回复反馈")
    public BaseResponse<String> replyFeedback(@PathVariable Long id, @RequestBody Map<String, String> body) {
        feedbackService.reply(id, body.get("reply"));
        return ResultUtils.success("回复成功");
    }
}
