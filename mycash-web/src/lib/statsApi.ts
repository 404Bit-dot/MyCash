import { http } from './http'
import type {
  CategoryBreakdownResponse,
  StatsOverviewResponse,
  TransactionPageResponse,
  TrendSeriesResponse,
} from '../types/api'

export async function fetchStatsOverview(params: { from?: string; to?: string }): Promise<StatsOverviewResponse> {
  const { data } = await http.get<StatsOverviewResponse>('/api/v1/stats/overview', { params })
  return data
}

export async function fetchStatsTrend(params: {
  from?: string
  to?: string
  granularity?: 'DAY' | 'WEEK' | 'MONTH' | 'YEAR'
  direction?: 'EXPENSE' | 'INCOME'
}): Promise<TrendSeriesResponse> {
  const { data } = await http.get<TrendSeriesResponse>('/api/v1/stats/trend', { params })
  return data
}

export async function fetchStatsByCategory(params: {
  from?: string
  to?: string
  direction?: 'EXPENSE' | 'INCOME'
}): Promise<CategoryBreakdownResponse> {
  const { data } = await http.get<CategoryBreakdownResponse>('/api/v1/stats/by-category', { params })
  return data
}

export async function fetchStatsDayTransactions(params: {
  date: string
  direction?: 'EXPENSE' | 'INCOME'
  page?: number
  size?: number
}): Promise<TransactionPageResponse> {
  const { data } = await http.get<TransactionPageResponse>('/api/v1/stats/day-transactions', { params })
  return data
}
