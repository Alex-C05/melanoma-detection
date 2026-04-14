package com.melanin.controller.patient;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.melanin.common.BaseResponse;
import com.melanin.common.ResultUtils;
import com.melanin.model.dto.MedicalRecordDto;
import com.melanin.service.MedicalRecordService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

/**
 * 患者端病历档案（关联检测结果与医生建议）
 */
@RestController
@RequestMapping("/patient/medical")
@Slf4j
public class PatientMedicalRecordController {

    @Resource
    private MedicalRecordService medicalRecordService;

    @GetMapping("/list")
    @Operation(summary = "我的病历分页列表")
    public BaseResponse<Page<MedicalRecordDto>> list(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        return ResultUtils.success(medicalRecordService.listMine(page, pageSize));
    }
}
