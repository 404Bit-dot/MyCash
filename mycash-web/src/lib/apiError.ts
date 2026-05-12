import type { AxiosError } from 'axios'

import type { ErrorBody } from '../types/api'

export function getApiMessage(err: unknown, fallback = '请求失败'): string {
  if (err && typeof err === 'object' && 'response' in err) {
    const ax = err as AxiosError<ErrorBody>
    const body = ax.response?.data
    if (body?.message) {
      return body.message
    }
    if (typeof ax.message === 'string' && ax.message) {
      return ax.message
    }
  }
  return fallback
}
