package com.melanin.model.dto;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 病情趋势分析报告 DTO
 */
@Data
public class DetectionTrendDto {

    /** 病情总体趋势: WORSENING(加重), IMPROVING(减轻), STABLE(稳定), UNKNOWN(不足数据) */
    private String trendStatus;

    /** trendStatus 的中文显示 */
    private String trendStatusText;

    /** 趋势状态对应的颜色类名（供前端使用） */
    private String trendStatusColor;

    /** 参与分析的检测次数 */
    private Integer recordCount;

    /** 首次检测时间 */
    private LocalDateTime firstRecordTime;

    /** 最近检测时间 */
    private LocalDateTime lastRecordTime;

    /** 检测时间跨度（天数） */
    private Long daySpan;

    /** 综合评估说明 */
    private String summary;

    /** 每次检测的详细数据（按时间正序，用于前端绘制趋势图） */
    private List<DetectionPoint> points;

    /** 加权趋势评分（-1 到 1 之间，越大越恶性） */
    private Double trendScore;

    /**
     * 每次检测的数据点
     */
    @Data
    public static class DetectionPoint {
        /** 检测记录ID */
        private Long id;
        /** 检测时间 */
        private LocalDateTime createTime;
        /** 恶性概率（0.0 - 1.0） */
        private Double probMalignant;
        /** 良性概率（0.0 - 1.0） */
        private Double probBenign;
        /** 置信度 */
        private Double confidence;
        /** AI 分类结果 */
        private String className;
        /** AI 分类结果中文 */
        private String classNameCn;
        /** 病情状态标签（该次检测当时的判定） */
        private String riskLevel;
        /** 病情状态中文 */
        private String riskLevelText;
        /** 医生建议（若有） */
        private String doctorAdvice;
        /** 图片 URL */
        private String imageUrl;
    }
}
