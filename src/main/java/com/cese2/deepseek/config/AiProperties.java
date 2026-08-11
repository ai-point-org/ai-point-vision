package com.cese2.deepseek.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Dify AI 平台配置
 * 对应 application.properties 中 ai.dify.* 配置项
 */
@Data
@Component
@ConfigurationProperties(prefix = "ai.dify")
public class AiProperties {

    /** Dify 通用基址（文件识别/录入/图片/招聘） */
    private String baseUrl;
    /** 智能问数基址 */
    private String biBaseUrl;
    /** 文件上传 + 智能文件识别 App Key */
    private String fileValidApiKey;
    /** 智能录入 App Key */
    private String autoInputApiKey;
    /** 智能图片识别 App Key */
    private String imageApiKey;
    /** 智能文生文（招聘） App Key */
    private String recruitmentApiKey;
    /** 智能问数 App Key */
    private String biApiKey;

    /** 文件上传完整 URL */
    public String getFilesUploadUrl() {
        return trimSlash(baseUrl) + "/v1/files/upload";
    }

    /** chat-messages 完整 URL（通用 Dify） */
    public String getChatMessagesUrl() {
        return trimSlash(baseUrl) + "/v1/chat-messages";
    }

    /** 智能问数 chat-messages 完整 URL */
    public String getBiChatMessagesUrl() {
        return trimSlash(biBaseUrl) + "/v1/chat-messages";
    }

    private static String trimSlash(String url) {
        if (url == null || url.isEmpty()) {
            return "";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
