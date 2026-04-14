package com.melanin.model.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class MedicalRecordDto {
    private Long id;
    private Long userId;
    private String userName;
    private Long detectionId;
    private String doctorAdvice;
    private LocalDateTime createTime;

    // 检测信息（通过 detectionId 关联）
    private String aiResult;
    private String className;
    private String classNameCn;
    private Double confidence;
    private Double probMalignant;
    private Double probBenign;
    private LocalDateTime detectionCreateTime;

    // 患者对本次检测的评价
    private Integer feedbackVote; // 1=准确 0=不准确 null=未评价
    private Boolean hasFeedback;

    // 检测图片（通过 detectionId 关联）
    private String imageUrl;
}
