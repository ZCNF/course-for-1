package com.alibaba.ticketsystem.service;

import com.alibaba.ticketsystem.entity.AfterSalePolicy;
import com.alibaba.ticketsystem.mapper.AfterSalePolicyMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * 售后策略业务逻辑层
 */
@Service
public class AfterSalePolicyService {

    @Autowired
    private AfterSalePolicyMapper afterSalePolicyMapper;

    /**
     * 分页查询所有启用的策略
     */
    public Page<AfterSalePolicy> pagePolicies(int currentPage, int pageSize) {
        Page<AfterSalePolicy> page = new Page<>(currentPage, pageSize);
        QueryWrapper<AfterSalePolicy> qw = new QueryWrapper<>();
        qw.orderByAsc("priority");
        return afterSalePolicyMapper.selectPage(page, qw);
    }

    /**
     * 查询所有启用的策略
     */
    public List<AfterSalePolicy> listEnabledPolicies() {
        QueryWrapper<AfterSalePolicy> qw = new QueryWrapper<>();
        qw.eq("enabled", 1);
        qw.eq("deleted", 0);
        qw.orderByAsc("priority");
        return afterSalePolicyMapper.selectList(qw);
    }

    /**
     * 根据ID获取策略
     */
    public AfterSalePolicy getPolicyById(Long id) {
        return afterSalePolicyMapper.selectById(id);
    }

    /**
     * 创建策略
     */
    public void createPolicy(AfterSalePolicy policy) {
        policy.setDeleted(0);
        policy.setEnabled(1);
        afterSalePolicyMapper.insert(policy);
    }

    /**
     * 更新策略
     */
    public void updatePolicy(AfterSalePolicy policy) {
        afterSalePolicyMapper.updateById(policy);
    }

    /**
     * 删除策略（逻辑删除）
     */
    public void deletePolicy(Long id) {
        AfterSalePolicy policy = afterSalePolicyMapper.selectById(id);
        if (policy != null) {
            policy.setDeleted(1);
            afterSalePolicyMapper.updateById(policy);
        }
    }

    /**
     * 根据工单分类和订单金额匹配策略
     * 这是AI智能客服的核心匹配逻辑
     *
     * @param category     工单分类
     * @param totalAmount  订单总金额
     * @param reputation   用户信誉分
     * @return 匹配到的最优策略，如果没有匹配到则返回null
     */
    public AfterSalePolicy matchPolicy(String category, BigDecimal totalAmount, Integer reputation) {
        QueryWrapper<AfterSalePolicy> qw = new QueryWrapper<>();
        qw.eq("category", category)
                .eq("enabled", 1)
                .eq("deleted", 0)
                .orderByAsc("priority");

        List<AfterSalePolicy> policies = afterSalePolicyMapper.selectList(qw);

        for (AfterSalePolicy policy : policies) {
            if (matchesCondition(policy, totalAmount, reputation)) {
                return policy;
            }
        }
        return null;
    }

    /**
     * 判断是否匹配策略条件
     */
    private boolean matchesCondition(AfterSalePolicy policy, BigDecimal totalAmount, Integer reputation) {
        String conditionType = policy.getConditionType();

        switch (conditionType) {
            case "ALWAYS":
                return true;

            case "AMOUNT_REPUTATION":
                return matchesAmount(policy, totalAmount) && matchesReputation(policy, reputation);

            case "AMOUNT":
                return matchesAmount(policy, totalAmount);

            case "REPUTATION":
                return matchesReputation(policy, reputation);

            default:
                return false;
        }
    }

    private boolean matchesAmount(AfterSalePolicy policy, BigDecimal totalAmount) {
        if (totalAmount == null) return false;
        BigDecimal min = policy.getMinAmount() != null ? policy.getMinAmount() : BigDecimal.ZERO;
        BigDecimal max = policy.getMaxAmount() != null ? policy.getMaxAmount() : new BigDecimal("999999.99");
        return totalAmount.compareTo(min) >= 0 && totalAmount.compareTo(max) <= 0;
    }

    private boolean matchesReputation(AfterSalePolicy policy, Integer reputation) {
        if (reputation == null) return false;
        Integer min = policy.getMinReputation() != null ? policy.getMinReputation() : 0;
        return reputation >= min;
    }
}
