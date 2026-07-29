<template>
  <div class="orders-page">
    <el-card shadow="never" class="orders-card">
      <template #header>
        <div class="card-header">
          <span><el-icon><ShoppingCart /></el-icon> 订单管理</span>
          <el-tag type="info" effect="plain" size="small">共 {{ orderData.total }} 条</el-tag>
        </div>
      </template>
      <el-table :data="orderData.records" style="width: 100%" stripe>
        <el-table-column prop="orderNo" label="订单编号" width="150" />
        <el-table-column prop="productName" label="商品名称" min-width="180" show-overflow-tooltip />
        <el-table-column prop="quantity" label="数量" width="60" align="center" />
        <el-table-column label="单价" width="100">
          <template #default="{row}">¥{{ row.unitPrice }}</template>
        </el-table-column>
        <el-table-column label="总金额" width="110">
          <template #default="{row}"><span style="font-weight:600;color:#e6a23c;">¥{{ row.totalAmount }}</span></template>
        </el-table-column>
        <el-table-column prop="orderStatus" label="订单状态" width="100">
          <template #default="{row}">
            <el-tag :type="orderStatusType(row.orderStatus)" size="small" effect="dark">{{ orderStatusName(row.orderStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="logisticsStatus" label="物流状态" width="100">
          <template #default="{row}">
            <el-tag size="small" effect="plain">{{ logisticsStatusName(row.logisticsStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="username" label="用户" width="100" />
        <el-table-column prop="orderTime" label="下单时间" width="180" />
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{row}">
            <el-button type="primary" size="small" @click="goCreateTicket(row.id)">创建工单</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pagination-wrapper">
        <el-pagination
          background
          @current-change="fetchOrders"
          :current-page="orderData.current"
          :page-size="orderData.size"
          :total="orderData.total"
          layout="total, prev, pager, next, jumper"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { requestOrdersPage } from '@/api/ticket'
import type { Orders } from '@/api/ticket/type'

const router = useRouter()

const orderData = reactive({
  records: [] as Array<Orders>,
  total: 0,
  size: 10,
  current: 1
})

const orderStatusType = (status: string) => {
  const map: Record<string, string> = {
    PENDING: 'info', PAID: 'warning', SHIPPED: '', DELIVERED: 'primary', COMPLETED: 'success', CANCELLED: 'danger'
  }
  return map[status] || 'info'
}

const orderStatusName = (status: string) => {
  const map: Record<string, string> = {
    PENDING: '待付款', PAID: '已付款', SHIPPED: '已发货', DELIVERED: '已送达', COMPLETED: '已完成', CANCELLED: '已取消'
  }
  return map[status] || status
}

const logisticsStatusName = (status: string) => {
  const map: Record<string, string> = {
    PENDING: '待发货', SHIPPED: '运输中', DELIVERED: '派送中', RECEIVED: '已签收'
  }
  return map[status] || status || '-'
}

const goCreateTicket = (orderId: number) => {
  router.push('/home/create?orderId=' + orderId)
}

const fetchOrders = async (current: number = 1) => {
  const res = await requestOrdersPage(current, 10)
  if (res.code == 200) {
    orderData.records = res.data.records
    orderData.total = res.data.total
    orderData.current = res.data.current
    orderData.size = res.data.size
  }
}

onMounted(() => fetchOrders())
</script>

<style scoped>
.orders-page {
  max-width: 1400px;
  margin: 0 auto;
}
.orders-card {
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
