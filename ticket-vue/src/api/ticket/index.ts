import request from "@/utils/request";
import type {R, Page, TicketVo, TicketMessageVo, Orders, TicketCreateRequest, TicketUpdateRequest, MessageRequest, DashboardStats, AfterSalePolicy, AiProcessLog, RegisterRequest, UserProfile} from './type'

//定义API路径
enum API{
    TICKET_PAGE = "/tickets",
    TICKET_DETAIL = "/tickets",
    ORDER_LIST = "/orders/1/10",
    CREATE_TICKET = "/tickets",
    UPDATE_TICKET = "/tickets",
    ADD_MESSAGE = "/tickets",
    DASHBOARD_STATS = "/dashboard/stats",
    PENDING_TICKETS = "/dashboard/pending-tickets",
    POLICIES = "/policies",
    AI_LOGS = "/ai-logs",
    REGISTER = "/user/register",
    PROFILE = "/user/profile",
    AGENTS = "/agents",
    ORDERS_PAGE = "/orders",
}

//发送工单分页列表请求接口
export const requestTicketPage = (current:number)=>{
    return request.get<any, R<Page<TicketVo>>>(`${API.TICKET_PAGE}?current=${current}&size=10`)
}

//发送工单详情请求接口
export const requestTicketDetail = (ticketId:number)=>{
    return request.get<any, R<TicketVo>>(`${API.TICKET_DETAIL}/${ticketId}`)
}

//发送订单列表请求接口
export const requestOrdersList = ()=>{
    return request.get<any, R<Page<Orders>>>(API.ORDER_LIST)
}

//订单分页
export const requestOrdersPage = (current:number, size:number)=>{
    return request.get<any, R<Page<Orders>>>(`${API.ORDERS_PAGE}/${current}/${size}`)
}

//创建工单请求接口
export const requestCreateTicket = (data : TicketCreateRequest)=>{
    return request.post<any, R<TicketVo>>(API.CREATE_TICKET, data)
}

//更新工单状态
export const requestUpdateTicket = (ticketId:number, data:TicketUpdateRequest)=>{
    return request.put<any, R<null>>(`${API.UPDATE_TICKET}/${ticketId}`, data)
}

//发送工单消息
export const requestAddMessage = (ticketId:number, data:MessageRequest)=>{
    return request.post<any, R<null>>(`${API.ADD_MESSAGE}/${ticketId}/messages`, data)
}

//仪表盘统计数据
export const requestDashboardStats = ()=>{
    return request.get<any, R<DashboardStats>>(API.DASHBOARD_STATS)
}

//待处理工单
export const requestPendingTickets = ()=>{
    return request.get<any, R<Array<TicketVo>>>(API.PENDING_TICKETS)
}

//策略列表
export const requestPolicies = (current:number)=>{
    return request.get<any, R<Page<AfterSalePolicy>>>(`${API.POLICIES}?current=${current}&size=10`)
}

//创建策略
export const requestCreatePolicy = (data:AfterSalePolicy)=>{
    return request.post<any, R<null>>(API.POLICIES, data)
}

//更新策略
export const requestUpdatePolicy = (id:number, data:AfterSalePolicy)=>{
    return request.put<any, R<null>>(`${API.POLICIES}/${id}`, data)
}

//删除策略
export const requestDeletePolicy = (id:number)=>{
    return request.delete<any, R<null>>(`${API.POLICIES}/${id}`)
}

//AI日志
export const requestAiLogs = (current:number, ticketId?:number)=>{
    let url = `${API.AI_LOGS}?current=${current}&size=10`
    if(ticketId) url += `&ticketId=${ticketId}`
    return request.get<any, R<Page<AiProcessLog>>>(url)
}

//用户注册
export const requestRegister = (data:RegisterRequest)=>{
    return request.post<any, R<null>>(API.REGISTER, data)
}

//获取用户信息
export const requestProfile = ()=>{
    return request.get<any, R<UserProfile>>(API.PROFILE)
}

//获取客服列表
export const requestAgents = ()=>{
    return request.get<any, R<Array<{id:number, nickname:string, username:string}>>>(API.AGENTS)
}