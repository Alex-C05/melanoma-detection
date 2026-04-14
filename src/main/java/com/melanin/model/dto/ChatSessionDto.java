package com.melanin.model.dto;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ChatSessionDto {
    private Long id;
    private Long patientId;
    private Long doctorId;
    private Integer status;
    private LocalDateTime createTime;
}