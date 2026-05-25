import { http } from './http'
import type { AiAnalysisMode, AiChatRequestBody, AiChatResponse, MonthlyAiReportResponse } from '../types/api'

export async function fetchMonthlyAiReport(
  month: string,
  mode: AiAnalysisMode = 'FAST',
): Promise<MonthlyAiReportResponse> {
  const { data } = await http.get<MonthlyAiReportResponse>('/api/v1/ai/monthly-report', {
    params: { month, mode },
  })
  return data
}

export async function postAiChat(body: AiChatRequestBody): Promise<AiChatResponse> {
  const { data } = await http.post<AiChatResponse>('/api/v1/ai/chat', body)
  return data
}
