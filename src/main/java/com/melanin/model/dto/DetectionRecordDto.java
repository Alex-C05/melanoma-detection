package com.melanin.model.dto;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class DetectionRecordDto {
    private Long id;
    private Long userId;
    private String imageUrl;
    private String aiResult;
    private String doctorAdvice;
    private Integer status;
    private LocalDateTime createTime;
    /** 当前用户对本次检测的反馈：1 准确 0 不准确，未反馈为 null */
    private Integer feedbackVote;
    private Boolean hasFeedback;
    /** 仅 analyze 接口返回，便于前端展示概率条 */
    private String className;
    private String classNameCn;
    private Double confidence;
    private Double probMalignant;
    private Double probBenign;
}