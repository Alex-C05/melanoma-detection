package com.melanin.controller.doctor;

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
 * 医生端壳页面中的「问题反馈处理」接口。
 * 前端请求路径为 /doctor/feedback/*；业务上仅管理员可处理反馈。
 */
@RestController
@RequestMapping("/doctor/feedback")
@Slf4j
@PreAuthorize("hasRole('ADMIN')")
public class DoctorFeedbackController {

    @Resource
    private FeedbackService feedbackService;

    @GetMapping("/list")
    @Operation(summary = "查询待处理反馈（医生端入口）")
    public BaseResponse<Page<FeedbackDto>> getPendingFeedback(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<FeedbackDto> pageInfo = feedbackService.getPendingFeedback(page, pageSize);
        return ResultUtils.success(pageInfo);
    }

    @GetMapping("/all")
    @Operation(summary = "查询全部反馈（医生端入口）")
    public BaseResponse<Page<FeedbackDto>> getAllFeedback(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<FeedbackDto> pageInfo = feedbackService.getAllFeedback(page, pageSize);
        return ResultUtils.success(pageInfo);
    }

    @PostMapping("/{id}/reply")
    @Operation(summary = "回复反馈（医生端入口）")
    public BaseResponse<String> replyFeedback(@PathVariable Long id, @RequestBody Map<String, String> body) {
        feedbackService.reply(id, body.get("reply"));
        return ResultUtils.success("回复成功");
    }
}
