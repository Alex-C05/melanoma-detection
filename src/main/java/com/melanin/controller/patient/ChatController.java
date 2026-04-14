package com.melanin.controller.patient;

//医患对话接口

import com.melanin.common.BaseResponse;
import com.melanin.common.ResultUtils;
import com.melanin.model.dto.ChatMessageDto;
import com.melanin.model.dto.ChatSessionDto;
import com.melanin.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;

/**
 * 医患对话接口（患者端）
 */
@RestController
@RequestMapping("/chat")
@Slf4j
public class ChatController {

    @Resource
    private ChatService chatService;

    /**
     * 患者发送消息给医生
     */
    @PostMapping("/send")
    @Operation(summary = "发送消息")
    public BaseResponse<ChatMessageDto> sendMessage(@RequestBody ChatMessageDto messageDto) {
        ChatMessageDto result = chatService.sendPatientMessage(messageDto);
        return ResultUtils.success(result);
    }

    /**
     * 查询患者的对话列表
     */
    @GetMapping("/sessions")
    @Operation(summary = "查询对话列表")
    public BaseResponse<List<ChatSessionDto>> getSessions() {
        List<ChatSessionDto> list = chatService.getPatientSessions();
        return ResultUtils.success(list);
    }

    /**
     * 查询对话历史消息
     */
    @GetMapping("/{sessionId}/messages")
    @Operation(summary = "查询对话历史")
    public BaseResponse<List<ChatMessageDto>> getMessages(@PathVariable Long sessionId) {
        List<ChatMessageDto> list = chatService.getSessionMessages(sessionId);
        return ResultUtils.success(list);
    }

    /**
     * 结束对话
     */
    @PostMapping("/{sessionId}/close")
    @Operation(summary = "结束对话")
    public BaseResponse<String> closeSession(@PathVariable Long sessionId) {
        chatService.closeSession(sessionId);
        return ResultUtils.success("对话已结束");
    }
}
