import { http } from './http'
import type {
  CreateTransactionRequest,
  ImportResultResponse,
  TransactionPageResponse,
  TransactionResponse,
} from '../types/api'

export async function fetchTransactions(params: {
  page?: number
  size?: number
  source?: string
  direction?: string
  from?: string
  to?: string
  q?: string
}): Promise<TransactionPageResponse> {
  const { data } = await http.get<TransactionPageResponse>('/api/v1/transactions', { params })
  return data
}

export async function fetchTransaction(id: number): Promise<TransactionResponse> {
  const { data } = await http.get<TransactionResponse>(`/api/v1/transactions/${id}`)
  return data
}

export async function createTransaction(body: CreateTransactionRequest): Promise<TransactionResponse> {
  const { data } = await http.post<TransactionResponse>('/api/v1/transactions', body)
  return data
}

export async function updateTransaction(
  id: number,
  body: Partial<CreateTransactionRequest> & {
    counterparty?: string | null
    description?: string | null
    categoryId?: number | null
    clearCategory?: boolean
  },
): Promise<TransactionResponse> {
  const { data } = await http.put<TransactionResponse>(`/api/v1/transactions/${id}`, body)
  return data
}

export async function deleteTransaction(id: number): Promise<void> {
  await http.delete(`/api/v1/transactions/${id}`)
}

export async function importAlipayCsv(file: File): Promise<ImportResultResponse> {
  const fd = new FormData()
  fd.append('file', file)
  const { data } = await http.post<ImportResultResponse>('/api/v1/transactions/import/alipay', fd)
  return data
}

export async function importWechatCsv(file: File): Promise<ImportResultResponse> {
  const fd = new FormData()
  fd.append('file', file)
  const { data } = await http.post<ImportResultResponse>('/api/v1/transactions/import/wechat', fd)
  return data
}
