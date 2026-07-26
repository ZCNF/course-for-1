package com.alibaba.ticketsystem.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class MessageRequest {

    @NotNull(message = "消息内容不能为空")
    @NotBlank(message = "消息内容不能为空")
    private String content;

    private String messageType = "TEXT";
}
