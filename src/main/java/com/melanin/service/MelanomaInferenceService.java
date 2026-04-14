package com.melanin.service;

import com.melanin.model.dto.MelanomaResultDto;

/**
 * 黑色素瘤图像分析服务接口
 */
public interface MelanomaInferenceService {

    /**
     * 分析图像并返回详细结果
     * @param absoluteFilePath 图像文件的绝对路径
     * @return 分析结果DTO
     */
    MelanomaResultDto analyzeImage(String absoluteFilePath);
}