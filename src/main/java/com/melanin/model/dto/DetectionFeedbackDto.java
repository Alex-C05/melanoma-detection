package com.melanin.model.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class DetectionFeedbackDto {
    private Long id;
    private Long detectionId;
    private Long userId;
    private Integer vote;
    private String comment;
    private LocalDateTime createTime;
}
