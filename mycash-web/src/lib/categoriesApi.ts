import { http } from './http'
import type { CategoryResponse } from '../types/api'

export async function fetchCategories(): Promise<CategoryResponse[]> {
  const { data } = await http.get<CategoryResponse[]>('/api/v1/categories')
  return data
}
