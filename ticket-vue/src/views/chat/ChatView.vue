<template>
  <div class="chat-container">
    <el-row :gutter="20">
      <!-- 会话列表 -->
      <el-col :span="8">
        <el-card class="chat-sidebar">
          <template #header>
            <div style="display: flex; justify-content: space-between; align-items: center;">
              <span>AI客服会话</span>
              <el-button type="primary" size="small" @click="router.push('/home/create')">新建工单</el-button>
            </div>
          </template>
          <div class="ticket-list">
            <div v-for="item in ticketList" :key="item.id"
              class="ticket-item"
              :class="{ active: selectedTicket?.id === item.id }"
              @click="selectTicket(item)">
              <div class="ticket-item-header">
                <span class="ticket-no">{{ item.ticketNo }}</span>
                <el-tag :type="statusTagType(item.status)" size="small">{{ item.statusName }}</el-tag>
              </div>
              <div class="ticket-title">{{ item.title }}</div>
              <div class="ticket-time">{{ item.createTime }}</div>
            </div>
            <el-empty v-if="ticketList.length === 0" description="暂无工单" />
          </div>
        </el-card>
      </el-col>

      <!-- 聊天区域 -->
      <el-col :span="16">
        <el-card class="chat-main">
          <template #header>
            <div v-if="selectedTicket" class="chat-header">
              <span>{{ selectedTicket.title }}</span>
              <div>
                <el-tag :type="statusTagType(selectedTicket.status)" size="small">{{ selectedTicket.statusName }}</el-tag>
                <el-button v-if="selectedTicket.status === 'RESOLVED'" size="small" style="margin-left: 8px;" @click="handleCloseTicket">关闭</el-button>
              </div>
            </div>
            <span v-else>选择一个工单开始对话</span>
          </template>

          <!-- 消息列表 -->
          <div class="message-list" ref="messageListRef">
            <div v-for="msg in messages" :key="msg.id" class="message-item" :class="msg.senderType.toLowerCase()">
              <div class="message-avatar">
                <el-avatar v-if="msg.senderType === 'USER'" icon="UserFilled" :size="32" />
                <el-avatar v-else-if="msg.senderType === 'AI'" :size="32" style="background: linear-gradient(135deg, #409eff, #764ba2);">AI</el-avatar>
                <el-avatar v-else-if="msg.senderType === 'AGENT'" icon="Service" :size="32" style="background: #67c23a;" />
                <el-avatar v-else icon="InfoFilled" :size="32" style="background: #909399;" />
              </div>
              <div class="message-body">
                <div class="message-header">
                  <span class="sender-name">{{ senderName(msg) }}</span>
                  <span class="message-time">{{ msg.createTime }}</span>
                </div>
                <div class="message-content" v-html="renderContent(msg)"></div>
              </div>
            </div>
            <el-empty v-if="messages.length === 0 && selectedTicket" description="暂无消息" />
            <div v-if="!selectedTicket" class="welcome">
              <el-icon size="64" color="#409eff"><ChatDotRound /></el-icon>
              <h3>欢迎使用AI智能客服</h3>
              <p>您可以在这里查看工单的AI处理进度<br>选择左侧工单即可查看详细对话</p>
            </div>
          </div>

          <!-- 输入区域 -->
          <div v-if="selectedTicket" class="message-input">
            <el-input
              v-model="newMessage"
              type="textarea"
              :rows="2"
              placeholder="输入消息，Ctrl+Enter发送..."
              @keyup.enter.ctrl="sendMessage"
            />
            <div class="input-footer">
              <span class="tip">按 Ctrl+Enter 发送</span>
              <el-button type="primary" :loading="sending" @click="sendMessage">发送</el-button>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { requestTicketPage, requestTicketDetail, requestAddMessage, requestUpdateTicket } from '@/api/ticket'
import type { TicketVo, TicketMessageVo } from '@/api/ticket/type'
import { useUserInfoStore } from '@/stores/userInfo'

const router = useRouter()
const stores = useUserInfoStore()

const ticketList = ref<Array<TicketVo>>([])
const selectedTicket = ref<TicketVo | null>(null)
const messages = ref<Array<TicketMessageVo>>([])
const newMessage = ref('')
const sending = ref(false)
const messageListRef = ref<HTMLElement>()

const statusTagType = (status: string) => {
  const map: Record<string, string> = {
    PENDING: 'info', AI_PROCESSING: 'warning', MANUAL_REVIEW: '',
    RESOLVED: 'success', CLOSED: 'danger'
  }
  return map[status] || 'info'
}

const senderName = (msg: TicketMessageVo) => {
  if (msg.senderType === 'AI') return 'AI客服(小智)'
  if (msg.senderType === 'USER') return msg.senderName || '用户'
  if (msg.senderType === 'AGENT') return msg.senderName || '客服'
  if (msg.senderType === 'SYSTEM') return '系统'
  return msg.senderType
}

const renderContent = (msg: TicketMessageVo) => {
  if (msg.senderType === 'AI') {
    return msg.content.replace(/\n/g, '<br>')
  }
  return msg.content
}

const scrollToBottom = () => {
  nextTick(() => {
    if (messageListRef.value) {
      messageListRef.value.scrollTop = messageListRef.value.scrollHeight
    }
  })
}

const selectTicket = async (ticket: TicketVo) => {
  selectedTicket.value = ticket
  const res = await requestTicketDetail(ticket.id!)
  if (res.code == 200) {
    selectedTicket.value = res.data
    messages.value = res.data.messages || []
    scrollToBottom()
  }
}

const sendMessage = async () => {
  if (!newMessage.value.trim() || !selectedTicket.value?.id) return
  sending.value = true
  try {
    const res = await requestAddMessage(selectedTicket.value.id, {
      content: newMessage.value.trim(),
      messageType: 'TEXT'
    })
    if (res.code == 200) {
      ElMessage.success('发送成功')
      newMessage.value = ''
      // 刷新消息
      const detail = await requestTicketDetail(selectedTicket.value.id)
      if (detail.code == 200) {
        messages.value = detail.data.messages || []
        scrollToBottom()
      }
    }
  } catch {
    ElMessage.error('发送失败')
  } finally {
    sending.value = false
  }
}

const handleCloseTicket = async () => {
  if (!selectedTicket.value?.id) return
  await requestUpdateTicket(selectedTicket.value.id, { status: 'CLOSED' })
  ElMessage.success('工单已关闭')
  const detail = await requestTicketDetail(selectedTicket.value.id)
  if (detail.code == 200) {
    selectedTicket.value = detail.data
    messages.value = detail.data.messages || []
  }
}

onMounted(async () => {
  const res = await requestTicketPage(1)
  if (res.code == 200) {
    ticketList.value = res.data.records
  }
})
</script>

<style scoped>
.chat-container {
  height: calc(100vh - 200px);
}
.chat-sidebar {
  height: 100%;
}
.chat-sidebar :deep(.el-card__body) {
  padding: 12px;
  overflow-y: auto;
  max-height: calc(100vh - 280px);
}
.chat-main {
  height: 100%;
  display: flex;
  flex-direction: column;
}
.chat-main :deep(.el-card__body) {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.chat-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.ticket-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.ticket-item {
  padding: 10px;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.2s;
  border: 1px solid #eee;
}
.ticket-item:hover, .ticket-item.active {
  background: #ecf5ff;
  border-color: #409eff;
}
.ticket-item-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 4px;
}
.ticket-no {
  font-weight: bold;
  font-size: 13px;
  color: #409eff;
}
.ticket-title {
  font-size: 13px;
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.ticket-time {
  font-size: 12px;
  color: #999;
  margin-top: 4px;
}
.message-list {
  flex: 1;
  overflow-y: auto;
  padding: 12px;
}
.message-item {
  display: flex;
  gap: 10px;
  margin-bottom: 16px;
}
.message-item.agent {
  flex-direction: row-reverse;
}
.message-item.agent .message-body {
  align-items: flex-end;
}
.message-item.system .message-body {
  align-items: center;
  width: 100%;
}
.message-item.system .message-content {
  background: #f4f4f5;
  color: #666;
  font-size: 12px;
  text-align: center;
  max-width: 100%;
}
.message-header {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 4px;
}
.message-item.agent .message-header {
  flex-direction: row-reverse;
}
.sender-name {
  font-size: 13px;
  font-weight: 500;
  color: #333;
}
.message-time {
  font-size: 11px;
  color: #999;
}
.message-content {
  padding: 8px 14px;
  border-radius: 12px;
  max-width: 80%;
  line-height: 1.5;
  word-break: break-word;
  background: #f0f0f0;
  color: #333;
}
.message-item.user .message-content {
  background: #409eff;
  color: #fff;
}
.message-item.ai .message-content {
  background: linear-gradient(135deg, #ecf5ff, #f0e6ff);
  border: 1px solid #d9ecff;
}
.welcome {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  color: #999;
}
.welcome h3 {
  margin: 16px 0 8px;
  color: #333;
}
.welcome p {
  text-align: center;
  line-height: 1.8;
}
.message-input {
  border-top: 1px solid #eee;
  padding-top: 12px;
}
.input-footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 8px;
}
.tip {
  font-size: 12px;
  color: #999;
}
</style>
