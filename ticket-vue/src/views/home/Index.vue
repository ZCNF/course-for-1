<template>
  <div class="dashboard">
    <!-- 统计卡片 -->
    <el-row :gutter="20" class="stat-row">
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-content">
            <div class="stat-info">
              <div class="stat-title">工单总数</div>
              <div class="stat-value">{{ stats.totalTickets }}</div>
            </div>
            <el-icon size="48" color="#409eff"><Document /></el-icon>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-content">
            <div class="stat-info">
              <div class="stat-title">待处理</div>
              <div class="stat-value warning">{{ stats.pendingCount }}</div>
            </div>
            <el-icon size="48" color="#e6a23c"><Clock /></el-icon>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-content">
            <div class="stat-info">
              <div class="stat-title">AI处理中</div>
              <div class="stat-value primary">{{ stats.aiProcessingCount }}</div>
            </div>
            <el-icon size="48" color="#409eff"><Loading /></el-icon>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-content">
            <div class="stat-info">
              <div class="stat-title">已解决</div>
              <div class="stat-value success">{{ stats.resolvedCount }}</div>
            </div>
            <el-icon size="48" color="#67c23a"><CircleCheckFilled /></el-icon>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20">
      <!-- 工单分类统计 -->
      <el-col :span="12">
        <el-card>
          <template #header>
            <span>工单分类统计</span>
          </template>
          <div class="category-stats">
            <div v-for="(count, key) in stats.categoryStats" :key="key" class="category-item">
              <div class="category-header">
                <span class="category-name">{{ categoryNameMap[key] || key }}</span>
                <span class="category-count">{{ count }}单</span>
              </div>
              <el-progress :percentage="getCategoryPercent(key)" :color="categoryColors[key]" />
            </div>
            <el-empty v-if="Object.keys(stats.categoryStats).length === 0" description="暂无数据" />
          </div>
        </el-card>
      </el-col>

      <!-- 待处理工单 -->
      <el-col :span="24" style="margin-top: 20px;">
        <el-card>
          <template #header>
            <span>待处理工单</span>
          </template>
          <el-table :data="pendingTickets" style="width: 100%" @row-click="(row:any)=>router.push('/home/tickets/'+row.id)">
            <el-table-column prop="ticketNo" label="编号" width="130" />
            <el-table-column prop="title" label="标题" min-width="200" />
            <el-table-column prop="categoryName" label="分类" width="100" />
            <el-table-column label="状态" width="120">
              <template #default="{row}">
                <el-tag :type="statusTagType(row.status)" size="small">{{statusName(row.status)}}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="createTime" label="创建时间" width="180" />
          </el-table>
          <el-empty v-if="pendingTickets.length === 0" description="暂无待处理工单" />
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" style="margin-top: 20px;">
      <!-- 快捷操作 -->
      <el-col :span="12">
        <el-card>
          <template #header>
            <span>快捷操作</span>
          </template>
          <div class="quick-actions">
            <el-button type="primary" size="large" @click="$router.push('/home/create')">
              <el-icon><Plus /></el-icon>创建工单
            </el-button>
            <el-button type="success" size="large" @click="$router.push('/home/chat')">
              <el-icon><ChatDotRound /></el-icon>AI客服
            </el-button>
            <el-button type="warning" size="large" @click="$router.push('/home/tickets')">
              <el-icon><List /></el-icon>工单列表
            </el-button>
            <el-button size="large" @click="$router.push('/main/orders')">
              <el-icon><ShoppingCart /></el-icon>订单管理
            </el-button>
          </div>
          <el-divider />
          <div class="system-info">
            <h4>系统信息</h4>
            <p>AI客服基于阿里百炼千问大模型</p>
            <p>支持退款退货、物流异常、商品破损、发票问题等场景</p>
            <p>SLA预警：超时自动升级处理</p>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { requestDashboardStats, requestPendingTickets } from '@/api/ticket'
import type { DashboardStats, TicketVo } from '@/api/ticket/type'

const router = useRouter()
const stats = ref<DashboardStats>({
  totalTickets: 0, pendingCount: 0, aiProcessingCount: 0,
  manualReviewCount: 0, resolvedCount: 0, closedCount: 0,
  todayTickets: 0, categoryStats: {}
})
const pendingTickets = ref<Array<TicketVo>>([])

const categoryNameMap: Record<string, string> = {
  REFUND: '退款退货', LOGISTICS: '物流异常',
  DAMAGE: '商品破损', INVOICE: '发票问题', OTHER: '其他'
}

const categoryColors: Record<string, string> = {
  REFUND: '#409eff', LOGISTICS: '#e6a23c',
  DAMAGE: '#f56c6c', INVOICE: '#67c23a', OTHER: '#909399'
}

const getCategoryPercent = (key: string) => {
  const total = Object.values(stats.value.categoryStats).reduce((a, b) => a + b, 0)
  if (total === 0) return 0
  return Math.round((stats.value.categoryStats[key] || 0) / total * 100)
}

onMounted(async () => {
  const res = await requestDashboardStats()
  if (res.code == 200) {
    stats.value = res.data
  }
  const pendingRes = await requestPendingTickets()
  if (pendingRes.code == 200) {
    pendingTickets.value = pendingRes.data
  }
})

const statusTagType = (status: string) => {
  const map: Record<string, string> = {
    PENDING: 'info', AI_PROCESSING: 'warning', MANUAL_REVIEW: '',
    RESOLVED: 'success', CLOSED: 'danger'
  }
  return map[status] || 'info'
}

const statusName = (status: string) => {
  const map: Record<string, string> = {
    PENDING: '待处理', AI_PROCESSING: 'AI处理中', MANUAL_REVIEW: '人工复核',
    RESOLVED: '已解决', CLOSED: '已关闭'
  }
  return map[status] || status
}
</script>

<style scoped>
.dashboard {
  padding: 0;
}
.stat-row {
  margin-bottom: 20px;
}
.stat-card {
  border-radius: 8px;
}
.stat-content {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.stat-title {
  font-size: 14px;
  color: #999;
  margin-bottom: 8px;
}
.stat-value {
  font-size: 28px;
  font-weight: bold;
  color: #333;
}
.stat-value.warning { color: #e6a23c; }
.stat-value.primary { color: #409eff; }
.stat-value.success { color: #67c23a; }
.category-stats {
  padding: 10px 0;
}
.category-item {
  margin-bottom: 16px;
}
.category-header {
  display: flex;
  justify-content: space-between;
  margin-bottom: 4px;
}
.category-name {
  font-size: 14px;
  color: #666;
}
.category-count {
  font-size: 14px;
  font-weight: bold;
  color: #333;
}
.quick-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}
.system-info {
  color: #666;
  font-size: 13px;
}
.system-info h4 {
  margin-bottom: 8px;
  color: #333;
}
.system-info p {
  margin: 4px 0;
}
</style>
