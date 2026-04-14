package com.melanin.model.dto;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class FeedbackDto {
    private Long id;
    private Long userId;
    private String content;
    private String imageUrl;
    private String reply;
    private Integer status;
    private LocalDateTime createTime;
}