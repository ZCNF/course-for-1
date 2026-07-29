<script setup lang="ts">
import { ref,reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { requestTicketPage } from '@/api/ticket'   // @/   src目录下  
import type {R, Page, TicketVo} from '@/api/ticket/type'

const router = useRouter()

const ticketData = reactive<Page<TicketVo>>({
  records:[],
  total:0,
  size:10,
  current:1,
  pages:0
})

// 搜索关键词
const searchKeyword = ref('')

const toTicketDetail = (id : number)=>{
  console.log("toTicketDetail", id)
  router.push("/home/tickets/" + id)
}

// 创建工单
const toCreateTicket = ()=>{
  router.push("/home/create")
}

onMounted(() => {
  console.log("通过onMounted初始化工单列表页面")
  pageTicketPage(ticketData.current, '')
})

//工单分页列表查询
const pageTicketPage = async (current : number, keyword?: string)=>{
  try{
    const kw = keyword ?? searchKeyword.value
    const res = await requestTicketPage(current, kw)
    console.log(res)
    if(res.code == 200){
      ticketData.current = res.data.current
      ticketData.size = res.data.size
      ticketData.total = res.data.total
      ticketData.records = res.data.records
    }else{
      ElMessage.error(res.msg)
    }
  }catch(error){
    // 错误已在拦截器中处理
  }
}

// 搜索
const handleSearch = ()=>{
  pageTicketPage(1, searchKeyword.value)
}

// 分页切换
const handlePageChange = (current: number)=>{
  pageTicketPage(current)
}

//根据状态获取样式
const statusTagType = (status: string) => {
  const map: Record<string, string> = {
    PENDING: 'info', AI_PROCESSING: 'warning', MANUAL_REVIEW: '',
    RESOLVED: 'success', CLOSED: 'danger'
  }
  return map[status] || 'info'
}

//根据状态获取状态中文名称
const statusTagName = (status: string) => {
  const map: Record<string, string> = {
    PENDING: '待处理', AI_PROCESSING: 'AI预处理中', MANUAL_REVIEW: '人工复核',
    RESOLVED: '已解决', CLOSED: '已关闭'
  }
  return map[status] || '待处理'
}

</script>

<template>
<div class="ticket-page">
  <!-- 搜索和操作栏 -->
  <el-card shadow="never" class="search-card">
    <div class="search-bar">
      <div class="search-left">
        <el-input v-model="searchKeyword" style="width: 280px" placeholder="🔍 搜索工单标题 / 编号 / 描述..." clearable @keyup.enter="handleSearch" />
        <el-button type="primary" @click="handleSearch">搜索</el-button>
      </div>
      <div class="search-right">
        <el-button type="primary" @click="toCreateTicket">
          <el-icon><Plus /></el-icon> 创建工单
        </el-button>
      </div>
    </div>
  </el-card>

  <!-- 工单列表 -->
  <el-card shadow="never" class="table-card">
    <template #header>
      <div class="table-header">
        <span><el-icon><Document /></el-icon> 工单列表</span>
        <el-tag type="info" effect="plain" size="small">共 {{ ticketData.total }} 条</el-tag>
      </div>
    </template>

    <el-table :data="ticketData.records" style="width: 100%" stripe>
      <el-table-column fixed prop="ticketNo" label="工单编号" width="140" />
      <el-table-column prop="title" label="工单标题" min-width="200" show-overflow-tooltip />
      <el-table-column prop="categoryName" label="分类" width="100" />
      <el-table-column prop="status" label="状态" width="130">
        <template #default="{row}">
          <el-tag :type="statusTagType(row.status)" effect="dark" size="small">{{statusTagName(row.status)}}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="优先级" width="80" align="center">
        <template #default="{row}">
          <el-tag :type="{LOW:'info',MEDIUM:'',HIGH:'warning',URGENT:'danger'}[row.priority] || 'info'" size="small" effect="plain">
            {{ {LOW:'低',MEDIUM:'中',HIGH:'高',URGENT:'紧急'}[row.priority] || row.priority }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="username" label="用户" width="100" />
      <el-table-column prop="agentName" label="客服" width="120" />
      <el-table-column prop="createTime" label="创建时间" width="180" />

      <el-table-column fixed="right" label="操作" width="140">
        <template #default="{row}">
          <el-button type="primary" size="small" @click="toTicketDetail(row.id)">查看详情</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-wrapper">
      <el-pagination
        background
        @current-change="handlePageChange"
        @prev-click="handlePageChange"
        @next-click="handlePageChange"
        :current-page="ticketData.current"
        :page-size="ticketData.size"
        :total="ticketData.total"
        layout="total, prev, pager, next, jumper"
      />
    </div>
  </el-card>
</div>
</template>

<style scoped>
.ticket-page {
  max-width: 1400px;
  margin: 0 auto;
}
.search-card {
  border-radius: 12px;
  margin-bottom: 16px;
}
.search-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
}
.search-left {
  display: flex;
  align-items: center;
  gap: 10px;
}
.search-right {
  display: flex;
  align-items: center;
  gap: 8px;
}
.table-card {
  border-radius: 12px;
}
.table-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-weight: 600;
  font-size: 15px;
  color: #303133;
}
.table-header .el-icon {
  vertical-align: middle;
  margin-right: 4px;
}
.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  padding-top: 16px;
}
</style>