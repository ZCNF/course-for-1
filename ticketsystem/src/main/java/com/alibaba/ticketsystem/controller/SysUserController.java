package com.alibaba.ticketsystem.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.ticketsystem.entity.SysUser;
import com.alibaba.ticketsystem.mapper.SysUserMapper;
import com.alibaba.ticketsystem.utils.ApiException;
import com.alibaba.ticketsystem.utils.R;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * <p>
 * 系统用户表 前端控制器
 * </p>
 *
 * @author YanTao
 * @since 2026-07-17
 */
@RestController
public class SysUserController {

    @Autowired
    private SysUserMapper sysUserMapper;

    // 用户注册
    @PostMapping("/user/register")
    public R<?> register(@Valid @RequestBody RegisterRequest registerRequest) {
        // 检查用户名是否已存在
        SysUser existUser = sysUserMapper.getUserByUsername(registerRequest.getUsername());
        if (existUser != null) {
            return R.failure("用户名已存在");
        }

        SysUser user = new SysUser();
        user.setUsername(registerRequest.getUsername());
        user.setPassword(registerRequest.getPassword());
        user.setNickname(registerRequest.getNickname());
        user.setEmail(registerRequest.getEmail());
        user.setPhone(registerRequest.getPhone());
        user.setRole("USER");
        user.setReputationScore(100);
        user.setDeleted(0);
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        sysUserMapper.insert(user);

        return R.success("注册成功");
    }

    // 获取当前用户信息
    @GetMapping("/user/profile")
    public R<?> getProfile() {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new ApiException("用户不存在");
        }
        user.setPassword(null); // 不返回密码
        return R.success("查询成功", user);
    }

    // 更新用户信息
    @PutMapping("/user/profile")
    public R<?> updateProfile(@RequestBody SysUser updateUser) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new ApiException("用户不存在");
        }
        if (updateUser.getNickname() != null) user.setNickname(updateUser.getNickname());
        if (updateUser.getEmail() != null) user.setEmail(updateUser.getEmail());
        if (updateUser.getPhone() != null) user.setPhone(updateUser.getPhone());
        user.setUpdateTime(LocalDateTime.now());
        sysUserMapper.updateById(user);
        return R.success("更新成功");
    }

    // 管理员：用户列表
    @SaCheckPermission("ticket:query")
    @GetMapping("/users")
    public R<?> pageUsers(@RequestParam(value = "current", defaultValue = "1") Integer current,
                          @RequestParam(value = "size", defaultValue = "10") Integer size) {
        Page<SysUser> page = new Page<>(current, size);
        QueryWrapper<SysUser> qw = new QueryWrapper<>();
        qw.eq("deleted", 0);
        qw.orderByDesc("create_time");
        Page<SysUser> result = sysUserMapper.selectPage(page, qw);
        // 隐藏密码
        if (result.getRecords() != null) {
            result.getRecords().forEach(u -> u.setPassword(null));
        }
        return R.success("用户列表查询成功", result);
    }

    // 获取所有客服列表（用于分配）
    @GetMapping("/agents")
    public R<?> listAgents() {
        QueryWrapper<SysUser> qw = new QueryWrapper<>();
        qw.eq("role", "AGENT").or().eq("role", "ADMIN");
        qw.eq("deleted", 0);
        java.util.List<SysUser> agents = sysUserMapper.selectList(qw);
        agents.forEach(a -> a.setPassword(null));
        return R.success("查询成功", agents);
    }

    @Data
    public static class RegisterRequest {
        @NotBlank(message = "用户名不能为空")
        @Size(min = 3, max = 16, message = "用户名必须是3-16个字符")
        private String username;

        @NotBlank(message = "密码不能为空")
        @Size(min = 3, max = 16, message = "密码必须是3-16个字符")
        private String password;

        @NotBlank(message = "昵称不能为空")
        private String nickname;

        private String email;
        private String phone;
    }
}
