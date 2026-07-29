<template>
  <div class="policy-page">
    <el-card shadow="never" class="policy-card">
      <template #header>
        <div class="card-header">
          <span><el-icon><Setting /></el-icon> 售后策略管理</span>
          <el-button type="primary" @click="showDialog(null)">
            <el-icon><Plus /></el-icon> 添加策略
          </el-button>
        </div>
      </template>
      <el-table :data="policyData.records" style="width: 100%" stripe>
        <el-table-column prop="policyName" label="策略名称" width="160" />
        <el-table-column label="适用分类" width="100">
          <template #default="{row}">{{ categoryName(row.category) }}</template>
        </el-table-column>
        <el-table-column label="条件类型" width="120">
          <template #default="{row}">{{ conditionTypeName(row.conditionType) }}</template>
        </el-table-column>
        <el-table-column label="金额范围" width="160">
          <template #default="{row}">¥{{ row.minAmount||0 }} ~ ¥{{ row.maxAmount||'不限' }}</template>
        </el-table-column>
        <el-table-column prop="minReputation" label="最低信誉" width="80" />
        <el-table-column label="处理动作" width="120">
          <template #default="{row}">
            <el-tag :type="actionType(row.action)" size="small">{{ actionName(row.action) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="priority" label="优先级" width="70" />
        <el-table-column label="状态" width="70">
          <template #default="{row}">
            <el-tag :type="row.enabled ? 'success' : 'info'" size="small">{{ row.enabled ? '启用' : '禁用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{row}">
            <el-button link type="primary" size="small" @click="showDialog(row)">编辑</el-button>
            <el-button link type="danger" size="small" @click="handleDelete(row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pagination-wrapper">
        <el-pagination
          background
          @current-change="fetchPolicies"
          :current-page="policyData.current"
          :page-size="policyData.size"
          :total="policyData.total"
          layout="total, prev, pager, next, jumper"
        />
      </div>
    </el-card>

    <!-- 编辑对话框 -->
    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑策略' : '添加策略'" width="600px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="策略名称">
          <el-input v-model="form.policyName" />
        </el-form-item>
        <el-form-item label="适用分类">
          <el-select v-model="form.category" style="width: 100%">
            <el-option label="退款退货" value="REFUND" />
            <el-option label="物流异常" value="LOGISTICS" />
            <el-option label="商品破损" value="DAMAGE" />
            <el-option label="发票问题" value="INVOICE" />
            <el-option label="其他" value="OTHER" />
          </el-select>
        </el-form-item>
        <el-form-item label="条件类型">
          <el-select v-model="form.conditionType" style="width: 100%">
            <el-option label="始终匹配" value="ALWAYS" />
            <el-option label="金额+信誉" value="AMOUNT_REPUTATION" />
            <el-option label="仅金额" value="AMOUNT" />
            <el-option label="仅信誉" value="REPUTATION" />
          </el-select>
        </el-form-item>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="最小金额">
              <el-input-number v-model="form.minAmount" :min="0" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="最大金额">
              <el-input-number v-model="form.maxAmount" :min="0" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="最低信誉">
          <el-slider v-model="form.minReputation" :min="0" :max="100" />
        </el-form-item>
        <el-form-item label="处理动作">
          <el-select v-model="form.action" style="width: 100%">
            <el-option label="自动通过" value="AUTO_APPROVE" />
            <el-option label="自动回复" value="AUTO_REPLY" />
            <el-option label="转人工" value="MANUAL" />
          </el-select>
        </el-form-item>
        <el-form-item label="回复模板">
          <el-input v-model="form.replyTemplate" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="优先级">
          <el-input-number v-model="form.priority" :min="0" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="form.enabled" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { requestPolicies, requestCreatePolicy, requestUpdatePolicy, requestDeletePolicy } from '@/api/ticket'
import type { AfterSalePolicy } from '@/api/ticket/type'

const policyData = reactive({
  records: [] as Array<AfterSalePolicy>,
  total: 0,
  size: 10,
  current: 1
})

const dialogVisible = ref(false)
const editingId = ref<number | null>(null)
const form = reactive<AfterSalePolicy>({
  policyName: '', category: 'REFUND', conditionType: 'ALWAYS',
  minAmount: 0, maxAmount: 99999, minReputation: 0,
  action: 'AUTO_REPLY', replyTemplate: '', priority: 0, enabled: 1
})

const categoryName = (c: string) => ({ REFUND: '退款退货', LOGISTICS: '物流异常', DAMAGE: '商品破损', INVOICE: '发票问题', OTHER: '其他' }[c] || c)
const conditionTypeName = (c: string) => ({ ALWAYS: '始终匹配', AMOUNT_REPUTATION: '金额+信誉', AMOUNT: '仅金额', REPUTATION: '仅信誉' }[c] || c)
const actionType = (a: string) => ({ AUTO_APPROVE: 'success', AUTO_REPLY: 'warning', MANUAL: 'danger' }[a] || '')
const actionName = (a: string) => ({ AUTO_APPROVE: '自动通过', AUTO_REPLY: '自动回复', MANUAL: '转人工' }[a] || a)

const fetchPolicies = async (current: number = 1) => {
  const res = await requestPolicies(current)
  if (res.code == 200) {
    policyData.records = res.data.records
    policyData.total = res.data.total
    policyData.current = res.data.current
  }
}

const showDialog = (policy: AfterSalePolicy | null) => {
  editingId.value = policy?.id || null
  if (policy) {
    Object.assign(form, policy)
  } else {
    Object.assign(form, { policyName: '', category: 'REFUND', conditionType: 'ALWAYS', minAmount: 0, maxAmount: 99999, minReputation: 0, action: 'AUTO_REPLY', replyTemplate: '', priority: 0, enabled: 1 })
  }
  dialogVisible.value = true
}

const handleSave = async () => {
  if (editingId.value) {
    const res = await requestUpdatePolicy(editingId.value, form)
    if (res.code == 200) ElMessage.success('更新成功')
  } else {
    const res = await requestCreatePolicy(form)
    if (res.code == 200) ElMessage.success('创建成功')
  }
  dialogVisible.value = false
  await fetchPolicies(policyData.current)
}

const handleDelete = async (id: number) => {
  await ElMessageBox.confirm('确定删除此策略？', '确认')
  const res = await requestDeletePolicy(id)
  if (res.code == 200) {
    ElMessage.success('删除成功')
    await fetchPolicies(policyData.current)
  }
}

onMounted(() => fetchPolicies())
</script>

<style scoped>
.policy-page {
  max-width: 1400px;
  margin: 0 auto;
}
.policy-card {
  border-radius: 12px;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-weight: 600;
  font-size: 15px;
  color: #303133;
}
.card-header .el-icon {
  vertical-align: middle;
  margin-right: 4px;
}
.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  padding-top: 16px;
}
</style>
