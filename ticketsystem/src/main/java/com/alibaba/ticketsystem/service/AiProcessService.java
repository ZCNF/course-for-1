package com.alibaba.ticketsystem.service;

import cn.hutool.core.date.DateUtil;
import com.alibaba.ticketsystem.entity.*;
import com.alibaba.ticketsystem.mapper.*;
import com.alibaba.ticketsystem.utils.ApiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * AI智能处理服务
 * 负责工单意图识别、策略匹配、自动回复生成、SLA监控
 */
@Service
public class AiProcessService {

    @Autowired
    private AfterSalePolicyService afterSalePolicyService;

    @Autowired
    private AfterSalePolicyMapper afterSalePolicyMapper;

    @Autowired
    private AiProcessLogMapper aiProcessLogMapper;

    @Autowired
    private TicketMapper ticketMapper;

    @Autowired
    private TicketMessageMapper ticketMessageMapper;

    @Autowired
    private OrdersMapper ordersMapper;

    @Autowired
    private SysUserMapper sysUserMapper;

    /** 关键词 -> 分类映射 */
    private static final Map<String, String> KEYWORD_CATEGORY_MAP = new LinkedHashMap<>();

    static {
        KEYWORD_CATEGORY_MAP.put("退款", "REFUND");
        KEYWORD_CATEGORY_MAP.put("退货", "REFUND");
        KEYWORD_CATEGORY_MAP.put("退钱", "REFUND");
        KEYWORD_CATEGORY_MAP.put("退费", "REFUND");
        KEYWORD_CATEGORY_MAP.put("不想要", "REFUND");
        KEYWORD_CATEGORY_MAP.put("退", "REFUND");

        KEYWORD_CATEGORY_MAP.put("物流", "LOGISTICS");
        KEYWORD_CATEGORY_MAP.put("快递", "LOGISTICS");
        KEYWORD_CATEGORY_MAP.put("运输", "LOGISTICS");
        KEYWORD_CATEGORY_MAP.put("发货", "LOGISTICS");
        KEYWORD_CATEGORY_MAP.put("未收到", "LOGISTICS");
        KEYWORD_CATEGORY_MAP.put("配送", "LOGISTICS");
        KEYWORD_CATEGORY_MAP.put("迟迟", "LOGISTICS");
        KEYWORD_CATEGORY_MAP.put("还没到", "LOGISTICS");
        KEYWORD_CATEGORY_MAP.put("到哪了", "LOGISTICS");

        KEYWORD_CATEGORY_MAP.put("破损", "DAMAGE");
        KEYWORD_CATEGORY_MAP.put("坏了", "DAMAGE");
        KEYWORD_CATEGORY_MAP.put("裂", "DAMAGE");
        KEYWORD_CATEGORY_MAP.put("碎", "DAMAGE");
        KEYWORD_CATEGORY_MAP.put("划痕", "DAMAGE");
        KEYWORD_CATEGORY_MAP.put("断裂", "DAMAGE");
        KEYWORD_CATEGORY_MAP.put("质量", "DAMAGE");
        KEYWORD_CATEGORY_MAP.put("瑕疵", "DAMAGE");
        KEYWORD_CATEGORY_MAP.put("变形", "DAMAGE");
        KEYWORD_CATEGORY_MAP.put("磨损", "DAMAGE");

        KEYWORD_CATEGORY_MAP.put("发票", "INVOICE");
        KEYWORD_CATEGORY_MAP.put("开票", "INVOICE");
        KEYWORD_CATEGORY_MAP.put("报销", "INVOICE");
        KEYWORD_CATEGORY_MAP.put("税", "INVOICE");
    }

    /** 通用安抚回复模板 */
    private static final List<String> GENERAL_REPLIES = Arrays.asList(
            "您好，感谢您的反馈。我们已经收到了您的问题，正在为您加急处理，请耐心等待。",
            "您好，收到您的反馈了。我们会尽快为您核实情况并给出解决方案。",
            "您好，感谢您的耐心等待。我们会优先处理您的问题，稍后会有客服与您联系。"
    );

    /**
     * AI意图识别 - 根据用户描述判断工单分类
     */
    public String classifyIntent(String description) {
        if (description == null || description.isEmpty()) {
            return "OTHER";
        }

        String desc = description.toLowerCase();

        // 关键词匹配
        for (Map.Entry<String, String> entry : KEYWORD_CATEGORY_MAP.entrySet()) {
            if (desc.contains(entry.getKey())) {
                return entry.getValue();
            }
        }

        return "OTHER";
    }

    /**
     * AI处理工单 - 在工单创建时调用
     * 1. 意图识别（如果分类为空）
     * 2. 策略匹配
     * 3. 生成AI回复
     * 4. 记录AI处理日志
     */
    @Transactional
    public AiProcessLog processTicket(Ticket ticket) {
        long startTime = System.currentTimeMillis();

        // 1. 获取关联订单信息
        Orders orders = ordersMapper.selectById(ticket.getOrderId());
        SysUser user = sysUserMapper.selectById(ticket.getUserId());

        // 2. 意图识别 - 如果分类为空，AI自动判断
        String category = ticket.getCategory();
        if (category == null || category.isEmpty() || "OTHER".equals(category)) {
            category = classifyIntent(ticket.getDescription());
            ticket.setCategory(category);
        }

        // 3. 策略匹配
        BigDecimal totalAmount = orders != null ? orders.getTotalAmount() : BigDecimal.ZERO;
        Integer reputation = user != null ? user.getReputationScore() : 100;

        AfterSalePolicy matchedPolicy = afterSalePolicyService.matchPolicy(category, totalAmount, reputation);

        String aiAction;
        String aiReply = "";
        String policyMatched = null;

        if (matchedPolicy != null) {
            policyMatched = matchedPolicy.getPolicyName();
            aiAction = matchedPolicy.getAction();

            // 根据策略动作执行不同处理
            switch (matchedPolicy.getAction()) {
                case "AUTO_APPROVE":
                    // 自动通过 - AI直接批准
                    aiReply = matchedPolicy.getReplyTemplate() != null ?
                            matchedPolicy.getReplyTemplate() :
                            "您的申请已自动审批通过。";

                    // 生成AI回复消息
                    createAiMessage(ticket, "AI_REPLY", aiReply);
                    ticket.setStatus("RESOLVED");
                    ticket.setResolveTime(LocalDateTime.now());
                    break;

                case "AUTO_REPLY":
                    // 自动回复 - AI回复后转人工
                    aiReply = matchedPolicy.getReplyTemplate() != null ?
                            matchedPolicy.getReplyTemplate() :
                            generateGeneralReply(ticket);

                    // 生成AI回复消息
                    createAiMessage(ticket, "AI_REPLY", aiReply);
                    ticket.setStatus("MANUAL_REVIEW");
                    break;

                case "MANUAL":
                    // 直接转人工
                    aiReply = matchedPolicy.getReplyTemplate() != null ?
                            matchedPolicy.getReplyTemplate() :
                            "您好，您的问题已转交人工客服处理，请耐心等待。";

                    createAiMessage(ticket, "AI_REPLY", aiReply);
                    ticket.setStatus("MANUAL_REVIEW");
                    break;

                default:
                    aiAction = "AUTO_REPLY";
                    aiReply = generateGeneralReply(ticket);
                    createAiMessage(ticket, "AI_REPLY", aiReply);
                    ticket.setStatus("MANUAL_REVIEW");
                    break;
            }
        } else {
            // 没有匹配到策略，生成通用回复并转人工
            aiAction = "MANUAL";
            aiReply = generateGeneralReply(ticket);
            createAiMessage(ticket, "AI_REPLY", aiReply);
            ticket.setStatus("MANUAL_REVIEW");
        }

        // 更新工单
        ticketMapper.updateById(ticket);

        // 4. 记录AI处理日志
        long executionTime = System.currentTimeMillis() - startTime;
        AiProcessLog log = new AiProcessLog();
        log.setTicketId(ticket.getId());
        log.setIntentResult(category);
        log.setPolicyMatched(policyMatched);
        log.setAiAction(aiAction);
        log.setAiReply(aiReply);
        log.setProcessDetail(String.format(
                "AI处理完成: 分类=%s, 策略=%s, 动作=%s, 耗时=%dms",
                category, policyMatched != null ? policyMatched : "无匹配策略", aiAction, executionTime
        ));
        log.setExecutionTime((int) executionTime);
        log.setCreateTime(LocalDateTime.now());
        aiProcessLogMapper.insert(log);

        return log;
    }

    /**
     * AI处理用户新消息 - 用户在工单中发送新消息时调用
     */
    @Transactional
    public void processNewMessage(Ticket ticket, TicketMessage userMessage) {
        // 1. AI分析用户消息意图
        String intent = classifyIntent(userMessage.getContent());

        // 2. 根据意图生成AI回复
        String aiReply;
        if (intent.equals(ticket.getCategory())) {
            // 意图与工单分类一致，继续按原策略处理
            aiReply = "您好，您的补充信息已收到，我们会一并处理。请耐心等待。";
        } else if (!"OTHER".equals(intent)) {
            // 意图变了，更新工单分类
            ticket.setCategory(intent);
            ticketMapper.updateById(ticket);
            aiReply = "您好，已注意到您的问题属于" + getCategoryName(intent) + "，已为您更新工单分类。";
        } else {
            aiReply = "您好，您的消息已收到，我们会尽快为您处理。";
        }

        // 3. 生成AI回复消息
        createAiMessage(ticket, "AI_REPLY", aiReply);

        // 4. 更新工单状态为AI处理中
        ticket.setStatus("AI_PROCESSING");
        ticketMapper.updateById(ticket);

        // 5. 记录AI处理日志
        AiProcessLog log = new AiProcessLog();
        log.setTicketId(ticket.getId());
        log.setMessageId(userMessage.getId());
        log.setIntentResult(intent);
        log.setAiAction("AUTO_REPLY");
        log.setAiReply(aiReply);
        log.setProcessDetail("AI处理用户新消息: 意图=" + intent);
        log.setExecutionTime(50);
        log.setCreateTime(LocalDateTime.now());
        aiProcessLogMapper.insert(log);

        // 6. 尝试匹配策略
        Orders orders = ordersMapper.selectById(ticket.getOrderId());
        SysUser user = sysUserMapper.selectById(ticket.getUserId());
        BigDecimal totalAmount = orders != null ? orders.getTotalAmount() : BigDecimal.ZERO;
        Integer reputation = user != null ? user.getReputationScore() : 100;

        AfterSalePolicy policy = afterSalePolicyService.matchPolicy(intent, totalAmount, reputation);
        if (policy != null && "AUTO_APPROVE".equals(policy.getAction())) {
            // 如果可以自动处理，直接完成
            ticket.setStatus("RESOLVED");
            ticket.setResolveTime(LocalDateTime.now());
            ticketMapper.updateById(ticket);
        }
    }

    /**
     * SLA监控检查 - 检查所有超时的工单
     */
    @Transactional
    public void checkSlaDeadlines() {
        LocalDateTime now = LocalDateTime.now();

        // 查询所有状态为AI_PROCESSING或MANUAL_REVIEW且SLA未预警的工单
        List<Ticket> processingTickets = ticketMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Ticket>()
                        .in("status", "AI_PROCESSING", "MANUAL_REVIEW", "PENDING")
                        .eq("deleted", 0)
                        .eq("sla_warning", 0)
                        .isNotNull("sla_deadline")
                        .lt("sla_deadline", now)
        );

        for (Ticket ticket : processingTickets) {
            // 标记SLA预警
            ticket.setSlaWarning(1);
            ticketMapper.updateById(ticket);

            // 发送系统提醒消息
            TicketMessage warningMsg = new TicketMessage();
            warningMsg.setTicketId(ticket.getId());
            warningMsg.setUserId(0L);
            warningMsg.setSenderType("SYSTEM");
            warningMsg.setMessageType("SYSTEM");
            warningMsg.setContent("⚠️ SLA预警：工单已超过处理时限，请尽快处理！");
            warningMsg.setDeleted(0);
            warningMsg.setCreateTime(LocalDateTime.now());
            ticketMessageMapper.insert(warningMsg);
        }

        // 查询SLA已升级的工单（超过SLA截止时间+2小时）
        List<Ticket> escalatedTickets = ticketMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Ticket>()
                        .in("status", "AI_PROCESSING", "MANUAL_REVIEW", "PENDING")
                        .eq("deleted", 0)
                        .eq("sla_escalated", 0)
                        .eq("sla_warning", 1)
                        .isNotNull("sla_deadline")
                        .lt("sla_deadline", now.minusHours(2))
        );

        for (Ticket ticket : escalatedTickets) {
            ticket.setSlaEscalated(1);
            ticket.setPriority("URGENT");
            ticketMapper.updateById(ticket);

            TicketMessage escalateMsg = new TicketMessage();
            escalateMsg.setTicketId(ticket.getId());
            escalateMsg.setUserId(0L);
            escalateMsg.setSenderType("SYSTEM");
            escalateMsg.setMessageType("SYSTEM");
            escalateMsg.setContent("🚨 SLA升级：工单严重超时，已自动升级为紧急优先级！");
            escalateMsg.setDeleted(0);
            escalateMsg.setCreateTime(LocalDateTime.now());
            ticketMessageMapper.insert(escalateMsg);
        }
    }

    /**
     * 创建AI消息
     */
    private void createAiMessage(Ticket ticket, String messageType, String content) {
        TicketMessage message = new TicketMessage();
        message.setTicketId(ticket.getId());
        message.setUserId(0L);
        message.setSenderType("AI");
        message.setMessageType(messageType);
        message.setContent(content);
        message.setDeleted(0);
        message.setCreateTime(LocalDateTime.now());
        ticketMessageMapper.insert(message);
    }

    /**
     * 生成通用回复
     */
    private String generateGeneralReply(Ticket ticket) {
        Random random = new Random();
        String reply = GENERAL_REPLIES.get(random.nextInt(GENERAL_REPLIES.size()));
        return reply;
    }

    /**
     * 获取分类中文名
     */
    private String getCategoryName(String category) {
        Map<String, String> map = Map.of(
                "REFUND", "退款退货", "LOGISTICS", "物流异常",
                "DAMAGE", "商品破损", "INVOICE", "发票问题", "OTHER", "其他"
        );
        return map.getOrDefault(category, "其他");
    }
}
