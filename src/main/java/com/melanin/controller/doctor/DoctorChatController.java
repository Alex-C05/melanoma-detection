package com.melanin.controller.doctor;
//患者沟通接口

import com.melanin.common.BaseResponse;
import com.melanin.common.ResultUtils;
import com.melanin.model.dto.ChatMessageDto;
import com.melanin.model.dto.ChatSessionDto;
import com.melanin.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;

/**
 * 医生端对话接口
 */
@RestController
@RequestMapping("/doctor/chat")
@Slf4j
@PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
public class DoctorChatController {

    @Resource
    private ChatService chatService;

    /**
     * 查询医生的待回复对话列表
     */
    @GetMapping("/sessions")
    @Operation(summary = "查询对话列表")
    public BaseResponse<List<ChatSessionDto>> getDoctorSessions() {
        List<ChatSessionDto> list = chatService.getDoctorSessions();
        return ResultUtils.success(list);
    }

    /**
     * 医生回复患者消息
     */
    @PostMapping("/reply")
    @Operation(summary = "回复患者")
    public BaseResponse<ChatMessageDto> replyMessage(@RequestBody ChatMessageDto messageDto) {
        ChatMessageDto result = chatService.sendDoctorMessage(messageDto);
        return ResultUtils.success(result);
    }

    /**
     * 查询对话历史
     */
    @GetMapping("/{sessionId}/messages")
    @Operation(summary = "查询对话历史")
    public BaseResponse<List<ChatMessageDto>> getMessages(@PathVariable Long sessionId) {
        List<ChatMessageDto> list = chatService.getSessionMessages(sessionId);
        return ResultUtils.success(list);
    }
}
