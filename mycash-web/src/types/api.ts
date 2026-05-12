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

export interface TransactionResponse {
  id: number
  source: string
  transactionNo: string
  transactionTime: string
  categoryId: number | null
  counterparty: string | null
  description: string | null
  amount: number
  direction: string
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
}

export interface ImportResultResponse {
  imported: number
  skippedDuplicate: number
  skippedInvalid: number
  errors: string[]
}
