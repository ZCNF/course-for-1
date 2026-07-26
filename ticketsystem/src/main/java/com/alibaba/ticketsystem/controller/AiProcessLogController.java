package com.alibaba.ticketsystem.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.alibaba.ticketsystem.entity.AiProcessLog;
import com.alibaba.ticketsystem.mapper.AiProcessLogMapper;
import com.alibaba.ticketsystem.utils.R;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * AI处理日志表 前端控制器
 * </p>
 *
 * @author YanTao
 * @since 2026-07-17
 */
@RestController
@RequestMapping("/ai-logs")
public class AiProcessLogController {

    @Autowired
    private AiProcessLogMapper aiProcessLogMapper;

    // 分页查询AI处理日志
    @SaCheckPermission("ticket:query")
    @GetMapping
    public R<?> pageLogs(@RequestParam(value = "current", defaultValue = "1") Integer current,
                         @RequestParam(value = "size", defaultValue = "10") Integer size,
                         @RequestParam(value = "ticketId", required = false) Long ticketId) {
        Page<AiProcessLog> page = new Page<>(current, size);
        QueryWrapper<AiProcessLog> qw = new QueryWrapper<>();
        qw.orderByDesc("create_time");
        if (ticketId != null) {
            qw.eq("ticket_id", ticketId);
        }
        Page<AiProcessLog> result = aiProcessLogMapper.selectPage(page, qw);
        return R.success("AI处理日志查询成功", result);
    }
}
