import { defineStore } from 'pinia'
import { computed, ref } from 'vue'

import { http } from '../lib/http'
import { clearTokens, getAccessToken, setTokens } from '../lib/tokens'
import type { LoginRequest, RegisterRequest, TokenResponse, UserResponse } from '../types/api'

export const useAuthStore = defineStore('auth', () => {
  const user = ref<UserResponse | null>(null)
  const bootstrapped = ref(false)
  const isAuthenticated = computed(() => user.value != null)

  async function fetchMe() {
    const { data } = await http.get<UserResponse>('/api/v1/users/me')
    user.value = data
    return data
  }

  async function login(body: LoginRequest) {
    const { data } = await http.post<TokenResponse>('/api/v1/auth/login', body)
    setTokens(data.accessToken, data.refreshToken)
    await fetchMe()
  }

  async function register(body: RegisterRequest) {
    const { data } = await http.post<TokenResponse>('/api/v1/auth/register', body)
    setTokens(data.accessToken, data.refreshToken)
    await fetchMe()
  }

  function clearSession() {
    user.value = null
  }

  function logout() {
    clearTokens()
    clearSession()
  }

  async function init() {
    if (!getAccessToken()) {
      bootstrapped.value = true
      return
    }
    try {
      await fetchMe()
    } catch {
      logout()
    } finally {
      bootstrapped.value = true
    }
  }

  return { user, bootstrapped, isAuthenticated, login, register, logout, clearSession, fetchMe, init }
})
