package com.melanin.controller.patient;

import com.melanin.common.BaseResponse;
import com.melanin.common.ResultUtils;
import com.melanin.model.dto.DetectionTrendDto;
import com.melanin.service.DetectionTrendService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;

/**
 * 病情趋势分析控制器
 */
@Slf4j
@RestController
@RequestMapping("/detection-trend")
@Tag(name = "病情趋势分析")
public class DetectionTrendController {

    @Resource
    private DetectionTrendService detectionTrendService;

    @Operation(summary = "获取当前患者的病情趋势分析报告")
    @GetMapping("/my")
    public BaseResponse<DetectionTrendDto> getMyTrend() {
        return ResultUtils.success(detectionTrendService.analyzeCurrentUserTrend());
    }

    @Operation(summary = "获取指定患者的病情趋势分析报告（医生/管理员）")
    @GetMapping("/patient")
    public BaseResponse<DetectionTrendDto> getPatientTrend(@RequestParam Long userId) {
        return ResultUtils.success(detectionTrendService.analyzeUserTrend(userId));
    }
}
