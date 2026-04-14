package com.melanin.service;

import com.melanin.model.dto.DetectionTrendDto;

/**
 * 病情趋势分析服务
 */
public interface DetectionTrendService {

    /**
     * 对当前登录患者的全部检测记录进行趋势分析
     */
    DetectionTrendDto analyzeCurrentUserTrend();

    /**
     * 对指定患者的检测记录进行趋势分析（供医生/管理员使用）
     * @param userId 患者ID
     */
    DetectionTrendDto analyzeUserTrend(Long userId);
}
