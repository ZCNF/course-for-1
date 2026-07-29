import request from "@/utils/request";
import type {R, Page, TicketVo, TicketMessageVo, Orders, TicketCreateRequest, TicketUpdateRequest, MessageRequest, DashboardStats, AfterSalePolicy, AiProcessLog, RegisterRequest, UserProfile} from './type'

/** 从 localStorage 获取 token（避免 Pinia 未初始化问题） */
const getToken = (): string => {
    try {
        const userStr = localStorage.getItem('user')
        if (userStr) {
            const user = JSON.parse(userStr)
            return user?.token || ''
        }
    } catch { /* ignore */ }
    return ''
}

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
export const requestTicketPage = (current:number, keyword?:string)=>{
    let url = `${API.TICKET_PAGE}?current=${current}&size=10`
    if(keyword){
        url += `&keyword=${encodeURIComponent(keyword)}`
    }
    return request.get<any, R<Page<TicketVo>>>(url)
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

/**
 * AI 流式对话
 * 使用 POST 方式获取 SSE 流
 * @param ticketId 工单ID
 * @param content 消息内容
 * @param onToken 收到每个 token 的回调
 * @param onDone 完成回调
 * @param onError 错误回调
 * @returns AbortController 用于取消请求
 */
export const requestAiChatStream = (
    ticketId: number,
    content: string,
    onToken: (token: string) => void,
    onDone: (fullContent: string) => void,
    onError: (error: string) => void
): AbortController => {
    const controller = new AbortController();
    const token = getToken();

    fetch('/api/ai/chat/stream', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        },
        body: JSON.stringify({ ticketId, content }),
        signal: controller.signal
    }).then(async response => {
        if (!response.ok) {
            onError(`请求失败: ${response.status}`);
            return;
        }

        const reader = response.body?.getReader();
        if (!reader) {
            onError('无法读取响应流');
            return;
        }

        const decoder = new TextDecoder();
        let buffer = '';
        let fullContent = '';

        while (true) {
            const { done, value } = await reader.read();
            if (done) break;

            buffer += decoder.decode(value, { stream: true });
            // 解析 SSE 格式
            const lines = buffer.split('\n');
            buffer = lines.pop() || ''; // 保留最后一个不完整的行

            for (const line of lines) {
                if (line.startsWith('event: ')) {
                    // 事件类型行，跳过
                    continue;
                }
                if (line.startsWith('data: ')) {
                    const data = line.substring(6).trim();
                    if (!data) continue;

                    try {
                        const parsed = JSON.parse(data);

                        // 处理各种事件类型
                        // 实际 SSE 格式可能因库而异，我们兼容两种格式
                        if (parsed.event === 'token' || data.startsWith('{')) {
                            // 直接解析 data 中的内容
                            const eventData = data.startsWith('{') ? parsed : null;
                            if (eventData) {
                                if (eventData.event === 'token' || (!eventData.event && eventData.data)) {
                                    const tokenText = eventData.data || '';
                                    if (tokenText) {
                                        fullContent += tokenText;
                                        onToken(tokenText);
                                    }
                                } else if (eventData.event === 'done' || eventData.event === 'complete') {
                                    onDone(eventData.data || fullContent);
                                } else if (eventData.event === 'error') {
                                    onError(eventData.data || 'AI回复异常');
                                }
                            }
                        }
                    } catch {
                        // 如果不是 JSON 格式，可能是纯文本 token
                        // SSE 标准格式: data: token text
                        if (data !== '[DONE]') {
                            // 检查是否是事件名:data 格式
                            if (data.startsWith('token:')) {
                                const tokenText = data.substring(6);
                                fullContent += tokenText;
                                onToken(tokenText);
                            } else if (data.startsWith('done:')) {
                                onDone(data.substring(5));
                            } else if (data.startsWith('error:')) {
                                onError(data.substring(6));
                            } else {
                                fullContent += data;
                                onToken(data);
                            }
                        } else {
                            onDone(fullContent);
                        }
                    }
                }
            }
        }

        // 流结束后如果还没有触发 done，则手动触发
        if (fullContent) {
            onDone(fullContent);
        }
    }).catch(err => {
        if (err.name !== 'AbortError') {
            onError('网络异常，请检查连接');
        }
    });

    return controller;
}

// 转人工客服
export const requestTransferToHuman = (ticketId: number) => {
    return request.post<any, R<null>>('/ai/chat/transfer', { ticketId })
}