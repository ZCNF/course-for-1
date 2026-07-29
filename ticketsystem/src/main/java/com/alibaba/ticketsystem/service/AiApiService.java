package com.alibaba.ticketsystem.service;

import com.alibaba.ticketsystem.entity.TicketMessage;
import com.alibaba.ticketsystem.entity.SysUser;
import com.alibaba.ticketsystem.mapper.TicketMessageMapper;
import com.alibaba.ticketsystem.mapper.SysUserMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * AI API 集成服务
 * 调用 OpenAI 兼容接口（支持阿里云百炼、DeepSeek、OpenAI 等）
 * 提供流式和非流式两种调用方式
 */
@Service
public class AiApiService {

    private static final Logger log = LoggerFactory.getLogger(AiApiService.class);

    @Autowired
    private TicketMessageMapper ticketMessageMapper;

    @Autowired
    private SysUserMapper sysUserMapper;

    /** 系统人设提示词 */
    private static final String SYSTEM_PROMPT = "你是一个电商平台的AI智能客服助手，名叫「小智」。\n" +
            "你的任务是帮助用户解决售后问题，包括退款退货、物流查询、商品破损、发票问题等。\n" +
            "回复要求：\n" +
            "1. 语气友好、热情，使用中文回复\n" +
            "2. 回复简洁明了，一般不超过200字\n" +
            "3. 如果用户问题无法解决，主动引导用户转人工客服\n" +
            "4. 涉及金额、赔付等需要人工审核的，请提示转人工处理\n" +
            "5. 不要编造订单信息，不确定的请引导用户查询";

    @Value("${ai.api.key:}")
    private String apiKey;

    @Value("${ai.api.url:https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions}")
    private String apiUrl;

    @Value("${ai.api.model:qwen-plus}")
    private String model;

    @Value("${ai.api.max-tokens:1024}")
    private int maxTokens;

    @Value("${ai.api.temperature:0.7}")
    private double temperature;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 流式调用 AI API，通过 SseEmitter 发送 Token
     */
    public void chatStream(Long ticketId, String userMessage, SseEmitter emitter) {
        try {
            // 1. 构建对话历史
            List<Map<String, String>> messages = buildConversationContext(ticketId, userMessage);

            // 2. 调用 AI API 流式接口
            String responseContent = callOpenAiStream(messages, emitter);

            if (responseContent == null || responseContent.isEmpty()) {
                responseContent = "您好，我是AI客服小智。请问有什么可以帮您的？";
                try {
                    emitter.send(SseEmitter.event().name("message").data(responseContent));
                } catch (IOException e) {
                    log.error("发送默认回复失败", e);
                }
            }

            // 3. 将完整 AI 回复存入数据库
            saveAiMessage(ticketId, responseContent);

            // 4. 发送完成事件
            emitter.send(SseEmitter.event().name("done").data(responseContent));

        } catch (Exception e) {
            log.error("AI流式处理失败", e);
            try {
                emitter.send(SseEmitter.event().name("error").data("AI服务暂时不可用，请稍后再试或转人工客服。"));
            } catch (IOException ex) {
                // ignore
            }
        } finally {
            emitter.complete();
        }
    }

    /**
     * 非流式调用（备用）
     */
    public String chat(Long ticketId, String userMessage) {
        try {
            List<Map<String, String>> messages = buildConversationContext(ticketId, userMessage);
            String reply = callOpenAi(messages);
            if (reply == null || reply.isEmpty()) {
                reply = "您好，我是AI客服小智。请问有什么可以帮您的？";
            }
            return reply;
        } catch (Exception e) {
            log.error("AI调用失败", e);
            return "您好，AI服务暂时不可用，已转接人工客服，请耐心等待。";
        }
    }

    /**
     * 构建对话上下文（包含最近10条历史消息 + 系统提示）
     */
    private List<Map<String, String>> buildConversationContext(Long ticketId, String currentMessage) {
        List<Map<String, String>> messages = new ArrayList<>();

        // 系统提示
        Map<String, String> systemMsg = new HashMap<>();
        systemMsg.put("role", "system");
        systemMsg.put("content", SYSTEM_PROMPT);
        messages.add(systemMsg);

        // 获取最近的历史消息（最多10条）
        List<TicketMessage> history = ticketMessageMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<TicketMessage>()
                        .eq("ticket_id", ticketId)
                        .eq("deleted", 0)
                        .in("sender_type", "USER", "AI", "AGENT")
                        .orderByAsc("create_time")
                        .last("LIMIT 10")
        );

        for (TicketMessage msg : history) {
            String role = switch (msg.getSenderType()) {
                case "USER" -> "user";
                case "AI" -> "assistant";
                case "AGENT" -> "assistant";
                default -> "user";
            };
            Map<String, String> historyMsg = new HashMap<>();
            historyMsg.put("role", role);
            historyMsg.put("content", msg.getContent());
            messages.add(historyMsg);
        }

        // 当前用户消息
        Map<String, String> userMsg = new HashMap<>();
        userMsg.put("role", "user");
        userMsg.put("content", currentMessage);
        messages.add(userMsg);

        return messages;
    }

    /**
     * 调用 OpenAI 兼容接口（流式）
     * 解析 SSE 事件流，通过 emitter 推送 token
     * @return 完整回复内容
     */
    private String callOpenAiStream(List<Map<String, String>> messages, SseEmitter emitter) throws Exception {
        if (apiKey == null || apiKey.isEmpty()) {
            log.warn("AI_API_KEY 未配置，使用默认回复");
            return null;
        }

        // 构建请求体
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", model);
        requestBody.put("stream", true);
        requestBody.put("max_tokens", maxTokens);
        requestBody.put("temperature", temperature);
        requestBody.put("messages", messages);

        String jsonBody = objectMapper.writeValueAsString(requestBody);

        // 建立 HTTP 连接
        URL url = URI.create(apiUrl).toURL();
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("POST");
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("Authorization", "Bearer " + apiKey);
        connection.setDoOutput(true);
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(60000);

        // 发送请求
        try (OutputStream os = connection.getOutputStream()) {
            os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            os.flush();
        }

        int responseCode = connection.getResponseCode();
        if (responseCode != 200) {
            String errorBody = readStream(connection.getErrorStream());
            log.error("AI API 返回错误: code={}, body={}", responseCode, errorBody);
            emitter.send(SseEmitter.event().name("error").data("AI服务异常，请稍后重试"));
            return null;
        }

        // 读取流式响应
        StringBuilder fullContent = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("data: ")) {
                    String data = line.substring(6).trim();
                    if ("[DONE]".equals(data)) {
                        break;
                    }
                    try {
                        // 解析 delta content
                        Map<String, Object> chunk = objectMapper.readValue(data, Map.class);
                        List<Map<String, Object>> choices = (List<Map<String, Object>>) chunk.get("choices");
                        if (choices != null && !choices.isEmpty()) {
                            Map<String, Object> delta = (Map<String, Object>) choices.get(0).get("delta");
                            if (delta != null && delta.containsKey("content")) {
                                String token = (String) delta.get("content");
                                if (token != null && !token.isEmpty()) {
                                    fullContent.append(token);
                                    emitter.send(SseEmitter.event().name("token").data(token));
                                }
                            }
                        }
                    } catch (Exception e) {
                        log.warn("解析AI流式响应行失败: {}", line);
                    }
                }
            }
        }

        return fullContent.toString();
    }

    /**
     * 调用 OpenAI 兼容接口（非流式）
     */
    private String callOpenAi(List<Map<String, String>> messages) throws Exception {
        if (apiKey == null || apiKey.isEmpty()) {
            log.warn("AI_API_KEY 未配置，使用默认回复");
            return null;
        }

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", model);
        requestBody.put("stream", false);
        requestBody.put("max_tokens", maxTokens);
        requestBody.put("temperature", temperature);
        requestBody.put("messages", messages);

        String jsonBody = objectMapper.writeValueAsString(requestBody);

        URL url = URI.create(apiUrl).toURL();
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("POST");
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("Authorization", "Bearer " + apiKey);
        connection.setDoOutput(true);
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);

        try (OutputStream os = connection.getOutputStream()) {
            os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            os.flush();
        }

        int responseCode = connection.getResponseCode();
        if (responseCode != 200) {
            String errorBody = readStream(connection.getErrorStream());
            log.error("AI API 返回错误: code={}, body={}", responseCode, errorBody);
            return null;
        }

        String responseBody = readStream(connection.getInputStream());
        Map<String, Object> result = objectMapper.readValue(responseBody, Map.class);
        List<Map<String, Object>> choices = (List<Map<String, Object>>) result.get("choices");
        if (choices != null && !choices.isEmpty()) {
            Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
            if (message != null && message.containsKey("content")) {
                return (String) message.get("content");
            }
        }

        return null;
    }

    /**
     * 保存 AI 回复消息到数据库
     */
    private void saveAiMessage(Long ticketId, String content) {
        TicketMessage aiMessage = new TicketMessage();
        aiMessage.setTicketId(ticketId);
        aiMessage.setUserId(0L);
        aiMessage.setSenderType("AI");
        aiMessage.setMessageType("AI_REPLY");
        aiMessage.setContent(content);
        aiMessage.setDeleted(0);
        aiMessage.setCreateTime(LocalDateTime.now());
        ticketMessageMapper.insert(aiMessage);
    }

    /**
     * 读取输入流为字符串
     */
    private String readStream(InputStream stream) throws IOException {
        if (stream == null) return "";
        StringBuilder sb = new StringBuilder();
        byte[] buffer = new byte[4096];
        int bytesRead;
        while ((bytesRead = stream.read(buffer)) != -1) {
            sb.append(new String(buffer, 0, bytesRead, StandardCharsets.UTF_8));
        }
        return sb.toString();
    }
}
