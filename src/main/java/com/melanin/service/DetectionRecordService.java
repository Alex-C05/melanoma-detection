package com.melanin.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.melanin.model.dto.DetectionRecordDto;
import com.melanin.model.entity.DetectionRecord;
import org.springframework.web.multipart.MultipartFile;

public interface DetectionRecordService extends IService<DetectionRecord> {
    DetectionRecordDto analyzeAndSave(MultipartFile file);

    Page<DetectionRecordDto> getUserHistory(Integer page, Integer pageSize);

    DetectionRecordDto getDetailById(Long id);

    Page<DetectionRecordDto> getPatientHistory(Long userId, Integer page, Integer pageSize);

    /** 获取指定患者的全部检测记录（不分页，用于趋势分析） */
    List<DetectionRecordDto> getAllRecordsByUserId(Long userId);
}