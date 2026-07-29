package com.alibaba.ticketsystem.service;

import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 内容审核服务
 * 对用户输入的文本进行违规内容拦截
 */
@Service
public class ContentModerationService {

    /** 违禁词列表（示例，实际使用时可扩展或接入第三方审核API） */
    private static final List<String> BLOCKED_KEYWORDS = Arrays.asList(
            "赌博", "色情", "毒品", "枪支", "弹药", "暴力", "恐怖",
            "诈骗", "传销", "走私", "洗钱", "赌博网站", "代刷",
            "外挂", "破解", "盗版", "违禁品", "管制刀具",
            "反动", "分裂", "邪教", "敏感"
    );

    /** 手机号正则 */
    private static final Pattern PHONE_PATTERN = Pattern.compile("1[3-9]\\d{9}");

    /** 邮箱正则 */
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");

    /** 链接正则 */
    private static final Pattern URL_PATTERN = Pattern.compile("https?://[\\w./?=&%-]+");

    /**
     * 审核文本内容
     * @param content 待审核内容
     * @return 审核结果，pass=true 表示通过，否则 reason 包含原因
     */
    public ModerationResult moderate(String content) {
        if (content == null || content.trim().isEmpty()) {
            return ModerationResult.pass();
        }

        String lowerContent = content.toLowerCase();

        // 1. 检查违禁词
        for (String keyword : BLOCKED_KEYWORDS) {
            if (lowerContent.contains(keyword)) {
                return ModerationResult.reject("内容包含违规词汇：" + keyword);
            }
        }

        // 2. 检查敏感个人信息泄露（手机号、邮箱）
        if (PHONE_PATTERN.matcher(content).find()) {
            return ModerationResult.reject("消息中请勿包含手机号码，保护个人隐私");
        }
        if (EMAIL_PATTERN.matcher(content).find()) {
            return ModerationResult.reject("消息中请勿包含邮箱地址，保护个人隐私");
        }

        // 3. 检查外链
        if (URL_PATTERN.matcher(content).find()) {
            return ModerationResult.reject("消息中请勿包含外部链接");
        }

        return ModerationResult.pass();
    }

    /**
     * 审核结果数据类
     */
    public static class ModerationResult {
        private final boolean pass;
        private final String reason;

        private ModerationResult(boolean pass, String reason) {
            this.pass = pass;
            this.reason = reason;
        }

        public static ModerationResult pass() {
            return new ModerationResult(true, null);
        }

        public static ModerationResult reject(String reason) {
            return new ModerationResult(false, reason);
        }

        public boolean isPass() { return pass; }
        public String getReason() { return reason; }
    }
}
