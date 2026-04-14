package com.melanin.controller.patient;

import com.melanin.common.BaseResponse;
import com.melanin.common.ResultUtils;
import com.melanin.model.dto.DetectionFeedbackDto;
import com.melanin.service.DetectionFeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

@RestController
@RequestMapping("/detection-feedback")
@Slf4j
public class DetectionFeedbackController {

    @Resource
    private DetectionFeedbackService detectionFeedbackService;

    @PostMapping("/submit")
    @Operation(summary = "提交检测结果反馈（1=点赞 0=点叉）")
    public BaseResponse<Long> submit(@RequestBody DetectionFeedbackDto dto) {
        Long id = detectionFeedbackService.submit(dto);
        return ResultUtils.success(id);
    }

    @GetMapping("/get")
    @Operation(summary = "查询当前用户对某检测记录的反馈")
    public BaseResponse<DetectionFeedbackDto> getByDetectionId(@RequestParam Long detectionId) {
        DetectionFeedbackDto dto = detectionFeedbackService.getByDetectionId(detectionId);
        return ResultUtils.success(dto);
    }
}
