<template>
  <div class="dashboard">
    <!-- 统计卡片行 -->
    <el-row :gutter="20" class="stat-row">
      <el-col :xs="12" :sm="12" :md="6">
        <el-card shadow="hover" class="stat-card stat-total">
          <div class="stat-content">
            <div class="stat-info">
              <div class="stat-label">工单总数</div>
              <div class="stat-value">{{ stats.totalTickets }}</div>
              <div class="stat-desc">今日新增 {{ stats.todayTickets }} 单</div>
            </div>
            <div class="stat-icon"><el-icon size="42"><Document /></el-icon></div>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <el-card shadow="hover" class="stat-card stat-pending">
          <div class="stat-content">
            <div class="stat-info">
              <div class="stat-label">待处理</div>
              <div class="stat-value warning">{{ stats.pendingCount }}</div>
              <div class="stat-desc">等待分配或处理</div>
            </div>
            <div class="stat-icon"><el-icon size="42"><Clock /></el-icon></div>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <el-card shadow="hover" class="stat-card stat-ai">
          <div class="stat-content">
            <div class="stat-info">
              <div class="stat-label">AI处理中</div>
              <div class="stat-value primary">{{ stats.aiProcessingCount }}</div>
              <div class="stat-desc">智能客服自动处理</div>
            </div>
            <div class="stat-icon"><el-icon size="42"><Loading /></el-icon></div>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <el-card shadow="hover" class="stat-card stat-resolved">
          <div class="stat-content">
            <div class="stat-info">
              <div class="stat-label">已解决</div>
              <div class="stat-value success">{{ stats.resolvedCount }}</div>
              <div class="stat-desc">已完成处理的工单</div>
            </div>
            <div class="stat-icon"><el-icon size="42"><CircleCheckFilled /></el-icon></div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 中部区域：分类统计 + 快捷操作 -->
    <el-row :gutter="20" class="mid-row">
      <!-- 工单分类统计 -->
      <el-col :md="14">
        <el-card shadow="never" class="section-card">
          <template #header>
            <div class="section-header">
              <span><el-icon><DataAnalysis /></el-icon> 工单分类统计</span>
            </div>
          </template>
          <div class="category-stats">
            <div v-for="(count, key) in stats.categoryStats" :key="key" class="category-item">
              <div class="category-header">
                <span class="category-name">{{ categoryNameMap[key] || key }}</span>
                <span class="category-count">{{ count }}单</span>
              </div>
              <el-progress :percentage="getCategoryPercent(key)" :color="categoryColors[key]" :stroke-width="12" />
            </div>
            <el-empty v-if="Object.keys(stats.categoryStats).length === 0" description="暂无数据" :image-size="80" />
          </div>
        </el-card>
      </el-col>

      <!-- 快捷操作 -->
      <el-col :md="10">
        <el-card shadow="never" class="section-card">
          <template #header>
            <div class="section-header">
              <span><el-icon><Opportunity /></el-icon> 快捷操作</span>
            </div>
          </template>
          <div class="quick-actions">
            <div class="action-grid">
              <div class="action-item" @click="$router.push('/home/create')">
                <div class="action-icon create"><el-icon size="28"><Plus /></el-icon></div>
                <span>创建工单</span>
              </div>
              <div class="action-item" @click="$router.push('/home/chat')">
                <div class="action-icon chat"><el-icon size="28"><ChatDotRound /></el-icon></div>
                <span>AI客服</span>
              </div>
              <div class="action-item" @click="$router.push('/home/tickets')">
                <div class="action-icon list"><el-icon size="28"><List /></el-icon></div>
                <span>工单列表</span>
              </div>
              <div class="action-item" @click="$router.push('/home/orders')">
                <div class="action-icon order"><el-icon size="28"><ShoppingCart /></el-icon></div>
                <span>订单管理</span>
              </div>
              <div class="action-item" @click="$router.push('/home/policies')">
                <div class="action-icon policy"><el-icon size="28"><Setting /></el-icon></div>
                <span>售后策略</span>
              </div>
            </div>
          </div>
          <el-divider />
          <div class="system-info">
            <div class="info-title"><el-icon><InfoFilled /></el-icon> 系统信息</div>
            <div class="info-tags">
              <el-tag size="small" effect="plain" color="#ecf5ff">🤖 AI 智能客服</el-tag>
              <el-tag size="small" effect="plain" type="warning">⏰ SLA 超时预警</el-tag>
              <el-tag size="small" effect="plain" type="success">🔄 自动分类</el-tag>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 待处理工单 -->
    <el-row :gutter="20" class="table-row">
      <el-col :span="24">
        <el-card shadow="never" class="section-card">
          <template #header>
            <div class="section-header">
              <span><el-icon><List /></el-icon> 待处理工单</span>
              <el-button text type="primary" size="small" @click="$router.push('/home/tickets')">
                查看全部 <el-icon><ArrowRight /></el-icon>
              </el-button>
            </div>
          </template>
          <el-table :data="pendingTickets" style="width: 100%" @row-click="(row:any)=>router.push('/home/tickets/'+row.id)" stripe>
            <el-table-column prop="ticketNo" label="编号" width="140" />
            <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
            <el-table-column prop="categoryName" label="分类" width="100" />
            <el-table-column label="状态" width="120">
              <template #default="{row}">
                <el-tag :type="statusTagType(row.status)" size="small" effect="dark">{{statusName(row.status)}}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="createTime" label="创建时间" width="180" />
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="{row}">
                <el-button link type="primary" size="small" @click.stop="router.push('/home/tickets/'+row.id)">
                  查看详情
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="pendingTickets.length === 0" description="暂无待处理工单" :image-size="80" />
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
/* ===== 仪表盘全局 ===== */
.dashboard {
  max-width: 1400px;
  margin: 0 auto;
}

/* ===== 统计卡片行 ===== */
.stat-row {
  margin-bottom: 20px;
}
.stat-card {
  border-radius: 12px;
  border: none;
  transition: transform 0.2s, box-shadow 0.2s;
  margin-bottom: 16px;
}
.stat-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.1) !important;
}
.stat-content {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.stat-info {
  flex: 1;
}
.stat-label {
  font-size: 14px;
  color: rgba(255, 255, 255, 0.75);
  margin-bottom: 6px;
}
.stat-value {
  font-size: 30px;
  font-weight: 700;
  color: #fff;
  line-height: 1.2;
  margin-bottom: 4px;
}
.stat-desc {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.6);
}
.stat-icon {
  flex-shrink: 0;
  width: 56px;
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(255, 255, 255, 0.15);
  border-radius: 14px;
  color: rgba(255, 255, 255, 0.85);
}
/* 各卡片主题色 */
.stat-total { background: linear-gradient(135deg, #667eea, #764ba2); }
.stat-pending { background: linear-gradient(135deg, #f093fb, #f5576c); }
.stat-ai { background: linear-gradient(135deg, #4facfe, #00f2fe); }
.stat-resolved { background: linear-gradient(135deg, #43e97b, #38f9d7); }

.stat-value.warning { color: #fff; }
.stat-value.primary { color: #fff; }
.stat-value.success { color: #fff; }

/* ===== 中部区域 ===== */
.mid-row {
  margin-bottom: 20px;
}
.section-card {
  border-radius: 12px;
  margin-bottom: 20px;
}
.section-card :deep(.el-card__header) {
  padding: 14px 20px;
  border-bottom: 1px solid #f0f0f0;
}
.section-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-weight: 600;
  font-size: 15px;
  color: #303133;
}
.section-header .el-icon {
  margin-right: 4px;
  vertical-align: middle;
}

/* ===== 分类统计 ===== */
.category-stats {
  padding: 4px 0;
}
.category-item {
  margin-bottom: 18px;
}
.category-item:last-child {
  margin-bottom: 0;
}
.category-header {
  display: flex;
  justify-content: space-between;
  margin-bottom: 6px;
}
.category-name {
  font-size: 13px;
  color: #606266;
  font-weight: 500;
}
.category-count {
  font-size: 13px;
  font-weight: 700;
  color: #303133;
}

/* ===== 快捷操作网格 ===== */
.quick-actions {
  padding: 4px 0;
}
.action-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
}
.action-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 16px 8px;
  border-radius: 12px;
  cursor: pointer;
  transition: all 0.25s;
  background: #f8f9fc;
  border: 1px solid transparent;
  font-size: 13px;
  color: #606266;
  font-weight: 500;
}
.action-item:hover {
  background: #ecf5ff;
  border-color: #409eff;
  transform: translateY(-2px);
  color: #409eff;
}
.action-icon {
  width: 48px;
  height: 48px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  color: #fff;
}
.action-icon.create { background: linear-gradient(135deg, #667eea, #764ba2); }
.action-icon.chat { background: linear-gradient(135deg, #4facfe, #00f2fe); }
.action-icon.list { background: linear-gradient(135deg, #f093fb, #f5576c); }
.action-icon.order { background: linear-gradient(135deg, #43e97b, #38f9d7); }
.action-icon.policy { background: linear-gradient(135deg, #fa709a, #fee140); }

/* ===== 系统信息 ===== */
.system-info {
  margin-top: 4px;
}
.info-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 10px;
}
.info-title .el-icon {
  vertical-align: middle;
  margin-right: 4px;
}
.info-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

/* ===== 表格区域 ===== */
.table-row {
  margin-bottom: 0;
}
</style>
