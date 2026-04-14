package com.melanin.controller.patient;
//检测结果查询接口
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.melanin.common.BaseResponse;
import com.melanin.common.ResultUtils;
import com.melanin.model.dto.DetectionRecordDto;
import com.melanin.service.DetectionRecordService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;

/**
 * 黑色素瘤检测接口（患者端）
 */
@RestController
@RequestMapping("/detection")
@Slf4j
public class DetectionController {

    @Resource
    private DetectionRecordService detectionRecordService;

    /**
     * 上传皮肤图片并完成 AI 分析，同时生成病历档案记录
     */
    @PostMapping("/analyze")
    @Operation(summary = "上传并分析（黑色素瘤演示）")
    public BaseResponse<DetectionRecordDto> analyze(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "image", required = false) MultipartFile image) {
        MultipartFile f = file != null && !file.isEmpty() ? file : image;
        DetectionRecordDto dto = detectionRecordService.analyzeAndSave(f);
        return ResultUtils.success(dto);
    }

    /**
     * 分页查询用户历史检测记录
     */
    @GetMapping("/history")
    @Operation(summary = "分页查询历史检测记录")
    public BaseResponse<Page<DetectionRecordDto>> getHistory(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<DetectionRecordDto> pageInfo = detectionRecordService.getUserHistory(page, pageSize);
        return ResultUtils.success(pageInfo);
    }

    /**
     * 查询单条检测详情（含AI结果+医生建议）
     */
    @GetMapping("/{id}")
    @Operation(summary = "查询检测详情")
    public BaseResponse<DetectionRecordDto> getDetail(@PathVariable Long id) {
        DetectionRecordDto dto = detectionRecordService.getDetailById(id);
        return ResultUtils.success(dto);
    }
}