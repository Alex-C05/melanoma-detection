package com.melanin.controller.doctor;
//病历管理接口
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.melanin.common.BaseResponse;
import com.melanin.common.ResultUtils;
import com.melanin.model.dto.DetectionRecordDto;
import com.melanin.model.dto.DetectionTrendDto;
import com.melanin.model.dto.MedicalRecordDto;
import com.melanin.service.DetectionRecordService;
import com.melanin.service.DetectionTrendService;
import com.melanin.service.MedicalRecordService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.Map;

/**
 * 医生端病历管理接口
 */
@RestController
@RequestMapping("/doctor/record")
@Slf4j
@PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
public class DoctorRecordController {

    @Resource
    private MedicalRecordService medicalRecordService;

    @Resource
    private DetectionRecordService detectionRecordService;

    @Resource
    private DetectionTrendService detectionTrendService;

    /**
     * 分页查询患者病历列表
     */
    @GetMapping("/list")
    @Operation(summary = "分页查询患者病历")
    public BaseResponse<Page<MedicalRecordDto>> getPatientRecords(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Long userId) {
        Page<MedicalRecordDto> pageInfo = medicalRecordService.getPatientRecords(page, pageSize, userId);
        return ResultUtils.success(pageInfo);
    }

    /**
     * 给病历添加医生建议
     */
    @PostMapping("/{recordId}/advice")
    @Operation(summary = "添加医生建议")
    public BaseResponse<String> addAdvice(@PathVariable Long recordId, @RequestBody Map<String, String> body) {
        medicalRecordService.addDoctorAdvice(recordId, body.get("advice"));
        return ResultUtils.success("建议已添加");
    }

    /**
     * 查询患者检测记录
     */
    @GetMapping("/detection/{userId}")
    @Operation(summary = "查询患者检测记录")
    public BaseResponse<Page<DetectionRecordDto>> getPatientDetection(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<DetectionRecordDto> pageInfo = detectionRecordService.getPatientHistory(userId, page, pageSize);
        return ResultUtils.success(pageInfo);
    }

    /**
     * 查询指定患者的病情趋势分析报告
     */
    @GetMapping("/trend/{userId}")
    @Operation(summary = "查询指定患者的病情趋势分析报告")
    public BaseResponse<DetectionTrendDto> getPatientTrend(@PathVariable Long userId) {
        return ResultUtils.success(detectionTrendService.analyzeUserTrend(userId));
    }
}