package com.alibaba.ticketsystem.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.ticketsystem.entity.Ticket;
import com.alibaba.ticketsystem.entity.TicketMessage;
import com.alibaba.ticketsystem.mapper.TicketMapper;
import com.alibaba.ticketsystem.mapper.TicketMessageMapper;
import com.alibaba.ticketsystem.service.AiApiService;
import com.alibaba.ticketsystem.service.ContentModerationService;
import com.alibaba.ticketsystem.service.TicketService;
import com.alibaba.ticketsystem.utils.R;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * AI 智能对话控制器
 * 提供流式 AI 回复、转人工、内容审核等功能
 */
@RestController
@RequestMapping("/ai/chat")
public class AiChatController {

    @Autowired
    private AiApiService aiApiService;

    @Autowired
    private TicketService ticketService;

    @Autowired
    private TicketMapper ticketMapper;

    @Autowired
    private TicketMessageMapper ticketMessageMapper;

    @Autowired
    private ContentModerationService contentModerationService;

    /**
     * 流式 AI 对话
     * 1. 内容审核
     * 2. 保存用户消息
     * 3. 流式调用 AI API
     * 4. 通过 SSE 推送回复
     */
    @SaCheckPermission("ticket:add")
    @PostMapping("/stream")
    public SseEmitter streamChat(@RequestBody Map<String, Object> request) {
        Long ticketId = Long.valueOf(request.get("ticketId").toString());
        String content = (String) request.get("content");

        // 创建 SseEmitter（超时 5 分钟）
        SseEmitter emitter = new SseEmitter(300000L);

        // 1. 内容审核
        ContentModerationService.ModerationResult moderation = contentModerationService.moderate(content);
        if (!moderation.isPass()) {
            try {
                emitter.send(SseEmitter.event().name("error").data(moderation.getReason()));
                emitter.complete();
                return emitter;
            } catch (Exception e) {
                return emitter;
            }
        }

        try {
            // 2. 校验工单是否存在
            Ticket ticket = ticketMapper.selectById(ticketId);
            if (ticket == null) {
                emitter.send(SseEmitter.event().name("error").data("工单不存在"));
                emitter.complete();
                return emitter;
            }

            // 3. 保存用户消息
            Long userId = StpUtil.getLoginIdAsLong();
            TicketMessage userMessage = new TicketMessage();
            userMessage.setTicketId(ticketId);
            userMessage.setUserId(userId);
            userMessage.setSenderType("USER");
            userMessage.setMessageType("TEXT");
            userMessage.setContent(content);
            userMessage.setDeleted(0);
            userMessage.setCreateTime(LocalDateTime.now());
            ticketMessageMapper.insert(userMessage);

            // 4. 更新工单状态为 AI 处理中
            ticket.setStatus("AI_PROCESSING");
            ticketMapper.updateById(ticket);

            // 5. 异步调用 AI API 流式接口
            // 使用新线程避免阻塞 SSE 连接
            new Thread(() -> {
                try {
                    aiApiService.chatStream(ticketId, content, emitter);
                } catch (Exception e) {
                    try {
                        emitter.send(SseEmitter.event().name("error").data("AI处理异常，请重试"));
                        emitter.complete();
                    } catch (Exception ex) {
                        // ignore
                    }
                }
            }).start();

        } catch (Exception e) {
            try {
                emitter.send(SseEmitter.event().name("error").data("系统异常，请稍后重试"));
                emitter.complete();
            } catch (Exception ex) {
                // ignore
            }
        }

        return emitter;
    }

    /**
     * 转人工客服
     * 将工单状态改为 MANUAL_REVIEW，并添加系统消息
     */
    @SaCheckPermission("ticket:add")
    @PostMapping("/transfer")
    public R<?> transferToHuman(@RequestBody Map<String, Object> request) {
        Long ticketId = Long.valueOf(request.get("ticketId").toString());

        Ticket ticket = ticketMapper.selectById(ticketId);
        if (ticket == null) {
            return R.failure("工单不存在");
        }

        // 更新工单状态为人工复核
        ticket.setStatus("MANUAL_REVIEW");
        ticketMapper.updateById(ticket);

        // 添加系统转人工消息
        TicketMessage systemMessage = new TicketMessage();
        systemMessage.setTicketId(ticketId);
        systemMessage.setUserId(0L);
        systemMessage.setSenderType("SYSTEM");
        systemMessage.setMessageType("SYSTEM");
        systemMessage.setContent("🔔 用户已申请转人工客服，请尽快处理。");
        systemMessage.setDeleted(0);
        systemMessage.setCreateTime(LocalDateTime.now());
        ticketMessageMapper.insert(systemMessage);

        return R.success("已转接人工客服，请耐心等待");
    }
}
