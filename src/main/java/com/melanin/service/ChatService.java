package com.melanin.service;
import com.baomidou.mybatisplus.extension.service.IService;
import com.melanin.model.dto.ChatMessageDto;
import com.melanin.model.dto.ChatSessionDto;
import com.melanin.model.entity.ChatMessage;
import com.melanin.model.entity.ChatSession;
import java.util.List;

public interface ChatService extends IService<ChatSession> {
    ChatMessageDto sendPatientMessage(ChatMessageDto dto);
    List<ChatSessionDto> getPatientSessions();
    List<ChatMessageDto> getSessionMessages(Long sessionId);
    void closeSession(Long sessionId);
    List<ChatSessionDto> getDoctorSessions();
    ChatMessageDto sendDoctorMessage(ChatMessageDto dto);
}
