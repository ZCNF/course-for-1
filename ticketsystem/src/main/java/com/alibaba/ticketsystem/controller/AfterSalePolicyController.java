package com.alibaba.ticketsystem.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.alibaba.ticketsystem.entity.AfterSalePolicy;
import com.alibaba.ticketsystem.service.AfterSalePolicyService;
import com.alibaba.ticketsystem.utils.R;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 售后策略表 前端控制器
 * </p>
 *
 * @author YanTao
 * @since 2026-07-17
 */
@RestController
@RequestMapping("/policies")
public class AfterSalePolicyController {

    @Autowired
    private AfterSalePolicyService afterSalePolicyService;

    // 分页查询策略列表
    @SaCheckPermission("ticket:query")
    @GetMapping
    public R<?> pagePolicies(@RequestParam(value = "current", defaultValue = "1") Integer current,
                             @RequestParam(value = "size", defaultValue = "10") Integer size) {
        Page<AfterSalePolicy> page = afterSalePolicyService.pagePolicies(current, size);
        return R.success("策略列表查询成功", page);
    }

    // 查询所有启用的策略
    @SaCheckPermission("ticket:query")
    @GetMapping("/enabled")
    public R<?> listEnabledPolicies() {
        return R.success("查询成功", afterSalePolicyService.listEnabledPolicies());
    }

    // 查询策略详情
    @SaCheckPermission("ticket:query")
    @GetMapping("/{id}")
    public R<?> getPolicy(@PathVariable("id") Long id) {
        AfterSalePolicy policy = afterSalePolicyService.getPolicyById(id);
        return R.success("查询成功", policy);
    }

    // 创建策略
    @SaCheckPermission("ticket:update")
    @PostMapping
    public R<?> createPolicy(@RequestBody AfterSalePolicy policy) {
        afterSalePolicyService.createPolicy(policy);
        return R.success("策略创建成功");
    }

    // 更新策略
    @SaCheckPermission("ticket:update")
    @PutMapping("/{id}")
    public R<?> updatePolicy(@PathVariable("id") Long id, @RequestBody AfterSalePolicy policy) {
        policy.setId(id);
        afterSalePolicyService.updatePolicy(policy);
        return R.success("策略更新成功");
    }

    // 删除策略
    @SaCheckPermission("ticket:update")
    @DeleteMapping("/{id}")
    public R<?> deletePolicy(@PathVariable("id") Long id) {
        afterSalePolicyService.deletePolicy(id);
        return R.success("策略删除成功");
    }
}
