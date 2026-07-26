<template>
  <div>
    <el-card>
      <template #header>
        <span>订单管理</span>
      </template>
      <el-table :data="orderData.records" style="width: 100%" stripe>
        <el-table-column prop="orderNo" label="订单编号" width="140" />
        <el-table-column prop="productName" label="商品名称" min-width="180" />
        <el-table-column prop="quantity" label="数量" width="60" />
        <el-table-column label="单价" width="100">
          <template #default="{row}">¥{{ row.unitPrice }}</template>
        </el-table-column>
        <el-table-column label="总金额" width="100">
          <template #default="{row}">¥{{ row.totalAmount }}</template>
        </el-table-column>
        <el-table-column prop="orderStatus" label="订单状态" width="100">
          <template #default="{row}">
            <el-tag :type="orderStatusType(row.orderStatus)" size="small">{{ orderStatusName(row.orderStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="logisticsStatus" label="物流状态" width="100">
          <template #default="{row}">
            <el-tag size="small">{{ logisticsStatusName(row.logisticsStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="username" label="用户" width="100" />
        <el-table-column prop="orderTime" label="下单时间" width="180" />
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{row}">
            <el-button link type="primary" size="small" @click="goCreateTicket(row.id)">创建工单</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        @current-change="fetchOrders"
        :current-page="orderData.current"
        :page-size="orderData.size"
        :total="orderData.total"
        layout="total, prev, pager, next"
        style="margin-top: 16px;"
      />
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
