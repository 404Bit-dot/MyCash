export interface TokenResponse {
  accessToken: string
  refreshToken: string
  tokenType: string
  expiresIn: number
}

export interface UserResponse {
  id: number
  username: string
  nickname: string
  createdAt: string
}

export interface LoginRequest {
  username: string
  password: string
}

export interface RegisterRequest {
  username: string
  password: string
  nickname?: string
}

export interface ErrorBody {
  code: string
  message: string
  details: Record<string, string>
}

export interface PingResponse {
  ok: boolean
  app: string
  time: string
}

export type TxSource = 'ALIPAY' | 'WECHAT' | 'MANUAL'
export type TxDirection = 'INCOME' | 'EXPENSE' | 'NEUTRAL'
export type TxFlowType = 'PAYMENT' | 'REFUND' | 'TRANSFER' | 'NEUTRAL' | 'OTHER'

export interface TransactionResponse {
  id: number
  source: string
  transactionNo: string
  orderNo: string | null
  relatedOrderNo: string | null
  transactionTime: string
  accountingTime: string
  categoryId: number | null
  counterparty: string | null
  description: string | null
  amount: number
  direction: string
  flowType: TxFlowType | string
  status: string | null
  createdAt: string
}

export interface TransactionPageResponse {
  content: TransactionResponse[]
  totalElements: number
  page: number
  size: number
}

export interface CreateTransactionRequest {
  transactionTime: string
  direction: TxDirection
  amount: number
  counterparty?: string
  description?: string
  status?: string
  categoryId?: number | null
}

export interface ImportResultResponse {
  imported: number
  skippedDuplicate: number
  skippedInvalid: number
  errors: string[]
}

export interface CategoryResponse {
  id: number
  parentId: number | null
  name: string
  sortOrder: number
  isSystem: boolean
}

export interface StatsOverviewResponse {
  from: string
  to: string
  totalExpense: number
  totalIncome: number
  expenseCount: number
  incomeCount: number
  net: number
}

export interface TrendPoint {
  period: string
  total: number
  count: number
}

export interface TrendSeriesResponse {
  granularity: string
  direction: string
  from: string
  to: string
  seriesTotal: number
  series: TrendPoint[]
}

export interface CategorySlice {
  categoryId: number | null
  name: string
  total: number
  count: number
  percent: number
}

export interface CategoryBreakdownResponse {
  direction: string
  from: string
  to: string
  slices: CategorySlice[]
}

export interface MonthlyAiReportResponse {
  yearMonth: string
  content: string
  generatedAt: string
  disclaimer: string
  analysisMode: string
  modelUsed: string
  /** 开始生成时服务端时间（ISO-8601） */
  generationStartedAt: string
  digestBuildDurationMs: number
  llmDurationMs: number
  totalDurationMs: number
}

export type AiAnalysisMode = 'DEEP' | 'FAST'

export interface AiChatRequestBody {
  message: string
  contextMonth?: string | null
  mode?: AiAnalysisMode | null
}

export interface AiChatResponse {
  reply: string
  generatedAt: string
  disclaimer: string
  analysisMode: string
  modelUsed: string
  generationStartedAt: string
  digestBuildDurationMs: number
  llmDurationMs: number
  totalDurationMs: number
}
