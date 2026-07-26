
//定义R类接口
export interface R<T>{
    code:number
    msg:string
    data:T
}

//定义Page类的接口
export interface Page<T>{
    total:number
    size:number
    current:number
    records:Array<T>
}


//定义TicketVo类的接口
export interface TicketVo{
    id?: number
    ticketNo: string
    userId: number
    username: string
    userNickname: string
    agentId:number
    agentName:string
    orderId:number
    orderNo:string
    title: string
    description: string
    category: string
    categoryName: string
    status:string
    statusName:string
    priority:string
    slaWarning:number
    slaEscalated:number
    slaDeadline:string
    createTime:string
    updateTime:string
    messages:Array<TicketMessageVo>
}

//定义工单消息
export interface TicketMessageVo {
  id?: number
  ticketId:number
  userId:number
  senderName:string
  senderType:string
  messageType:string
  content:string
  aiProcessResult:string
  humanFeedback:string
  createTime:string
}

//定义订单信息
export interface Orders {
  id?: number
  orderNo:string
  userId:number
  productName:string
  quantity:number
  unitPrice:number
  totalAmount:number
  orderStatus:string
  paymentStatus:string
  logisticsStatus:string
  logisticsNo:string
  orderTime:string
  payTime:string
  deliverTime:string
  receiveTime:string
  deleted:number
  createTime:string
  updateTime:string
}

//定义创建工单表单
export interface TicketCreateRequest{
    ordersId:number
    title:string
    description:string
    category:string
}

//定义更新工单请求
export interface TicketUpdateRequest{
    status?:string
    category?:string
    priority?:string
    agentId?:number
}

//发送消息请求
export interface MessageRequest{
    content:string
    messageType?:string
}

//仪表盘统计
export interface DashboardStats{
    totalTickets:number
    pendingCount:number
    aiProcessingCount:number
    manualReviewCount:number
    resolvedCount:number
    closedCount:number
    todayTickets:number
    myTickets?:number
    slaWarningCount?:number
    categoryStats:Record<string,number>
}

//售后策略
export interface AfterSalePolicy{
    id?:number
    policyName:string
    category:string
    conditionType:string
    minAmount?:number
    maxAmount?:number
    minReputation?:number
    action:string
    replyTemplate?:string
    priority:number
    enabled:number
    deleted?:number
    createTime?:string
    updateTime?:string
}

//AI处理日志
export interface AiProcessLog{
    id:number
    ticketId:number
    messageId?:number
    intentResult:string
    policyMatched:string
    aiAction:string
    aiReply:string
    processDetail:string
    executionTime:number
    createTime:string
}

//注册请求
export interface RegisterRequest{
    username:string
    password:string
    nickname:string
    email?:string
    phone?:string
}

//用户信息
export interface UserProfile{
    id:number
    username:string
    nickname:string
    email:string
    phone:string
    avatar:string
    role:string
    reputationScore:number
    createTime:string
}
