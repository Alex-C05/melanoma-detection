package com.melanin.model.dto;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ChatMessageDto {
    private Long id;
    private Long sessionId;
    private Long senderId;
    private String senderRole;
    private String content;
    private LocalDateTime createTime;
}