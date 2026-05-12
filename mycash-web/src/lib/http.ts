import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios'

import { clearTokens, getAccessToken, getRefreshToken, setTokens } from './tokens'
import type { TokenResponse } from '../types/api'

const baseURL = import.meta.env.VITE_API_BASE || 'http://localhost:8080'

type HttpHooks = { onSessionCleared?: () => void }

let hooks: HttpHooks = {}

export function configureHttp(next: HttpHooks) {
  hooks = next
}

export const http = axios.create({
  baseURL,
  withCredentials: true,
  headers: { 'Content-Type': 'application/json' },
})

function isAuthPublicPath(url: string) {
  return (
    url.includes('/api/v1/auth/login') ||
    url.includes('/api/v1/auth/register') ||
    url.includes('/api/v1/auth/refresh')
  )
}

http.interceptors.request.use((config) => {
  if (config.data instanceof FormData) {
    delete config.headers['Content-Type']
  }
  const path = config.url || ''
  if (!isAuthPublicPath(path)) {
    const token = getAccessToken()
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
  }
  return config
})

type ConfigWithRetry = InternalAxiosRequestConfig & { _retry?: boolean }

let refreshing = false
const queue: Array<(token: string | null) => void> = []

http.interceptors.response.use(
  (r) => r,
  async (error: AxiosError) => {
    const status = error.response?.status
    const original = error.config as ConfigWithRetry | undefined
    if (!original || status !== 401) {
      return Promise.reject(error)
    }

    const authHeader = original.headers?.Authorization
    const hadBearer =
      typeof authHeader === 'string' && authHeader.startsWith('Bearer ')
    if (!hadBearer) {
      return Promise.reject(error)
    }

    if (original.url?.includes('/api/v1/auth/refresh')) {
      clearTokens()
      hooks.onSessionCleared?.()
      queue.forEach((cb) => cb(null))
      queue.length = 0
      refreshing = false
      return Promise.reject(error)
    }

    if (original._retry) {
      return Promise.reject(error)
    }

    const storedRefresh = getRefreshToken()
    if (!storedRefresh) {
      clearTokens()
      hooks.onSessionCleared?.()
      return Promise.reject(error)
    }

    if (refreshing) {
      return new Promise((resolve, reject) => {
        queue.push((token) => {
          if (!token) {
            reject(error)
            return
          }
          original.headers = original.headers || {}
          original.headers.Authorization = `Bearer ${token}`
          original._retry = true
          resolve(http(original))
        })
      })
    }

    original._retry = true
    refreshing = true
    try {
      const { data } = await axios.post<TokenResponse>(
        `${baseURL}/api/v1/auth/refresh`,
        { refreshToken: storedRefresh },
        { withCredentials: true, headers: { 'Content-Type': 'application/json' } },
      )
      setTokens(data.accessToken, data.refreshToken)
      queue.forEach((cb) => cb(data.accessToken))
      queue.length = 0
      original.headers = original.headers || {}
      original.headers.Authorization = `Bearer ${data.accessToken}`
      refreshing = false
      return http(original)
    } catch {
      clearTokens()
      hooks.onSessionCleared?.()
      queue.forEach((cb) => cb(null))
      queue.length = 0
      refreshing = false
      return Promise.reject(error)
    }
  },
)
