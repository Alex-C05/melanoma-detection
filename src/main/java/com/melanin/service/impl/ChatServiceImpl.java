package com.melanin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.melanin.common.enums.ErrorCode;
import com.melanin.exception.BusinessException;
import com.melanin.mapper.ChatMessageMapper;
import com.melanin.mapper.ChatSessionMapper;
import com.melanin.model.dto.ChatMessageDto;
import com.melanin.model.dto.ChatSessionDto;
import com.melanin.model.entity.ChatMessage;
import com.melanin.model.entity.ChatSession;
import com.melanin.service.ChatService;
import com.melanin.service.UserService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
public class ChatServiceImpl extends ServiceImpl<ChatSessionMapper, ChatSession> implements ChatService {

    @Resource
    private ChatMessageMapper chatMessageMapper;

    @Resource
    private UserService userService;

    @Override
    public ChatMessageDto sendPatientMessage(ChatMessageDto dto) {
        Long patientId = userService.getCurrentUserId();
        ChatSession session;
        if (dto.getSessionId() == null) {
            session = new ChatSession();
            session.setPatientId(patientId);
            session.setDoctorId(userService.findAnyDoctorUserId());
            session.setStatus(0);
            save(session);
        } else {
            session = getById(dto.getSessionId());
            if (session == null || !Objects.equals(session.getPatientId(), patientId)) {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "会话无效");
            }
        }
        ChatMessage msg = new ChatMessage();
        msg.setSessionId(session.getId());
        msg.setSenderId(patientId);
        msg.setSenderRole("PATIENT");
        msg.setContent(dto.getContent());
        chatMessageMapper.insert(msg);
        return toMsgDto(msg);
    }

    @Override
    public List<ChatSessionDto> getPatientSessions() {
        Long patientId = userService.getCurrentUserId();
        LambdaQueryWrapper<ChatSession> w = new LambdaQueryWrapper<>();
        w.eq(ChatSession::getPatientId, patientId).orderByDesc(ChatSession::getCreateTime);
        List<ChatSession> list = list(w);
        return toSessionDtoList(list);
    }

    @Override
    public List<ChatMessageDto> getSessionMessages(Long sessionId) {
        assertSessionReadable(sessionId);
        LambdaQueryWrapper<ChatMessage> w = new LambdaQueryWrapper<>();
        w.eq(ChatMessage::getSessionId, sessionId).orderByAsc(ChatMessage::getCreateTime);
        List<ChatMessage> list = chatMessageMapper.selectList(w);
        List<ChatMessageDto> out = new ArrayList<>();
        for (ChatMessage m : list) {
            out.add(toMsgDto(m));
        }
        return out;
    }

    @Override
    public void closeSession(Long sessionId) {
        assertSessionReadable(sessionId);
        ChatSession s = getById(sessionId);
        s.setStatus(1);
        updateById(s);
    }

    @Override
    public List<ChatSessionDto> getDoctorSessions() {
        Long doctorId = userService.getCurrentUserId();
        LambdaQueryWrapper<ChatSession> w = new LambdaQueryWrapper<>();
        w.and(q -> q.eq(ChatSession::getDoctorId, doctorId).or().isNull(ChatSession::getDoctorId));
        w.eq(ChatSession::getStatus, 0);
        w.orderByDesc(ChatSession::getCreateTime);
        List<ChatSession> list = list(w);
        return toSessionDtoList(list);
    }

    @Override
    public ChatMessageDto sendDoctorMessage(ChatMessageDto dto) {
        Long doctorId = userService.getCurrentUserId();
        if (dto.getSessionId() == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "缺少 sessionId");
        }
        ChatSession session = getById(dto.getSessionId());
        if (session == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "会话不存在");
        }
        if (session.getDoctorId() == null) {
            session.setDoctorId(doctorId);
            updateById(session);
        } else if (!Objects.equals(session.getDoctorId(), doctorId)) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "无权回复此会话");
        }
        ChatMessage msg = new ChatMessage();
        msg.setSessionId(session.getId());
        msg.setSenderId(doctorId);
        msg.setSenderRole("DOCTOR");
        msg.setContent(dto.getContent());
        chatMessageMapper.insert(msg);
        return toMsgDto(msg);
    }

    private void assertSessionReadable(Long sessionId) {
        Long uid = userService.getCurrentUserId();
        String role = userService.getCurrentUserRole();
        ChatSession s = getById(sessionId);
        if (s == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "会话不存在");
        }
        if ("ROLE_ADMIN".equals(role)) {
            return;
        }
        if ("ROLE_USER".equals(role)) {
            if (!Objects.equals(s.getPatientId(), uid)) {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "无权查看");
            }
            return;
        }
        if ("ROLE_DOCTOR".equals(role) || "ROLE_ADMIN".equals(role)) {
            if (s.getDoctorId() != null && !Objects.equals(s.getDoctorId(), uid) && !"ROLE_ADMIN".equals(role)) {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "无权查看");
            }
            return;
        }
        throw new BusinessException(ErrorCode.OPERATION_ERROR, "无权查看");
    }

    private ChatMessageDto toMsgDto(ChatMessage m) {
        ChatMessageDto d = new ChatMessageDto();
        BeanUtils.copyProperties(m, d);
        return d;
    }

    private List<ChatSessionDto> toSessionDtoList(List<ChatSession> list) {
        List<ChatSessionDto> out = new ArrayList<>();
        for (ChatSession s : list) {
            ChatSessionDto d = new ChatSessionDto();
            BeanUtils.copyProperties(s, d);
            out.add(d);
        }
        return out;
    }
}
