package com.alibaba.ticketsystem.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.ticketsystem.entity.Orders;
import com.alibaba.ticketsystem.entity.SysUser;
import com.alibaba.ticketsystem.entity.Ticket;
import com.alibaba.ticketsystem.mapper.OrdersMapper;
import com.alibaba.ticketsystem.mapper.SysUserMapper;
import com.alibaba.ticketsystem.mapper.TicketMapper;
import com.alibaba.ticketsystem.utils.R;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 仪表盘/工作台 统计控制器
 */
@RestController
@RequestMapping("/dashboard")
public class DashboardController {

    @Autowired
    private TicketMapper ticketMapper;

    @Autowired
    private OrdersMapper ordersMapper;

    @Autowired
    private SysUserMapper sysUserMapper;

    // 仪表盘统计数据
    @SaCheckPermission("ticket:query")
    @GetMapping("/stats")
    public R<?> getDashboardStats() {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUser user = sysUserMapper.selectById(userId);
        boolean isUser = "USER".equals(user.getRole());

        Map<String, Object> stats = new HashMap<>();

        // 工单总数 - USER只看自己的
        QueryWrapper<Ticket> totalQw = new QueryWrapper<>();
        totalQw.eq("deleted", 0);
        if (isUser) totalQw.eq("user_id", userId);
        long totalTickets = ticketMapper.selectCount(totalQw);
        stats.put("totalTickets", totalTickets);

        // 各状态数量
        String[] statuses = {"PENDING", "AI_PROCESSING", "MANUAL_REVIEW", "RESOLVED", "CLOSED"};
        String[] statusKeys = {"pendingCount", "aiProcessingCount", "manualReviewCount", "resolvedCount", "closedCount"};
        for (int i = 0; i < statuses.length; i++) {
            QueryWrapper<Ticket> qw = new QueryWrapper<>();
            qw.eq("deleted", 0).eq("status", statuses[i]);
            if (isUser) qw.eq("user_id", userId);
            long count = ticketMapper.selectCount(qw);
            stats.put(statusKeys[i], count);
        }

        // 分类统计
        QueryWrapper<Ticket> categoryQw = new QueryWrapper<>();
        categoryQw.eq("deleted", 0);
        if (isUser) categoryQw.eq("user_id", userId);
        List<Ticket> allTickets = ticketMapper.selectList(categoryQw);
        Map<String, Long> categoryStats = allTickets.stream()
                .collect(Collectors.groupingBy(Ticket::getCategory, Collectors.counting()));
        stats.put("categoryStats", categoryStats);

        // 今日新增工单
        QueryWrapper<Ticket> todayQw = new QueryWrapper<>();
        todayQw.eq("deleted", 0)
                .apply("DATE(create_time) = CURDATE()");
        if (isUser) todayQw.eq("user_id", userId);
        long todayTickets = ticketMapper.selectCount(todayQw);
        stats.put("todayTickets", todayTickets);

        // 我的工单（仅客服/管理员）
        if (!isUser) {
            QueryWrapper<Ticket> myQw = new QueryWrapper<>();
            myQw.eq("deleted", 0).eq("agent_id", userId);
            long myTickets = ticketMapper.selectCount(myQw);
            stats.put("myTickets", myTickets);

            // SLA预警数量
            QueryWrapper<Ticket> slaQw = new QueryWrapper<>();
            slaQw.eq("deleted", 0).eq("sla_warning", 1).eq("sla_escalated", 0);
            long slaWarningCount = ticketMapper.selectCount(slaQw);
            stats.put("slaWarningCount", slaWarningCount);
        }

        return R.success("统计数据查询成功", stats);
    }

    // 待处理工单列表（首页快捷展示）
    @SaCheckPermission("ticket:query")
    @GetMapping("/pending-tickets")
    public R<?> getPendingTickets() {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUser user = sysUserMapper.selectById(userId);

        QueryWrapper<Ticket> qw = new QueryWrapper<>();
        qw.eq("deleted", 0);
        if ("USER".equals(user.getRole())) {
            qw.eq("user_id", userId);
            qw.in("status", "PENDING", "AI_PROCESSING", "MANUAL_REVIEW");
        } else {
            qw.in("status", "PENDING", "AI_PROCESSING", "MANUAL_REVIEW");
        }
        qw.orderByDesc("create_time");
        qw.last("LIMIT 5");

        List<Ticket> pendingList = ticketMapper.selectList(qw);
        return R.success("查询成功", pendingList);
    }
}
