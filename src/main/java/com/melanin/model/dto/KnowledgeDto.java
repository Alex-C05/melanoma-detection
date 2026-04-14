package com.melanin.model.dto;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class KnowledgeDto {
    private Long id;
    private String title;
    private String content;
    private String author;
    private LocalDateTime createTime;
}