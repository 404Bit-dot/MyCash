<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { http } from '../lib/http'
import { getApiMessage } from '../lib/apiError'
import { useAuthStore } from '../stores/auth'
import type { PingResponse } from '../types/api'

const router = useRouter()
const auth = useAuthStore()

const ping = ref<PingResponse | null>(null)
const pingError = ref('')
const loadingPing = ref(false)

async function loadPing() {
  loadingPing.value = true
  pingError.value = ''
  try {
    const { data } = await http.get<PingResponse>('/api/v1/ping')
    ping.value = data
  } catch (e) {
    ping.value = null
    pingError.value = getApiMessage(e, '无法连接后端')
  } finally {
    loadingPing.value = false
  }
}

onMounted(() => {
  void loadPing()
})
</script>

<template>
  <div class="page">
    <a-card class="hero" :bordered="false">
      <a-typography-title :level="2">MyCash</a-typography-title>
      <a-typography-paragraph type="secondary" class="lede">
        个人财务管理 — 认证、流水与账单导入。
      </a-typography-paragraph>
      <a-space wrap :size="12" v-if="!auth.isAuthenticated">
        <a-button type="primary" size="large" @click="router.push({ name: 'login' })">登录</a-button>
        <a-button size="large" @click="router.push({ name: 'register' })">注册</a-button>
      </a-space>
      <a-space wrap :size="12" v-else>
        <a-button type="primary" size="large" @click="router.push({ name: 'transactions' })">消费流水</a-button>
        <a-button size="large" @click="router.push({ name: 'stats' })">统计分析</a-button>
        <a-button size="large" @click="router.push({ name: 'aiInsights' })">AI 分析</a-button>
        <a-button size="large" @click="router.push({ name: 'transactionImport' })">导入 CSV</a-button>
      </a-space>
    </a-card>

    <a-card title="服务状态" :bordered="false">
      <a-typography-text type="secondary">
        <code>GET /api/v1/ping</code>
        <a-button type="link" size="small" :loading="loadingPing" @click="loadPing">刷新</a-button>
      </a-typography-text>
      <div v-if="loadingPing" style="margin-top: 12px">
        <a-skeleton active />
      </div>
      <a-alert v-else-if="pingError" type="error" show-icon :message="pingError" style="margin-top: 12px" />
      <a-descriptions v-else-if="ping" size="small" bordered :column="1" style="margin-top: 12px">
        <a-descriptions-item label="ok">{{ ping.ok }}</a-descriptions-item>
        <a-descriptions-item label="app">{{ ping.app }}</a-descriptions-item>
        <a-descriptions-item label="time">{{ ping.time }}</a-descriptions-item>
      </a-descriptions>
    </a-card>

    <a-card v-if="auth.isAuthenticated && auth.user" title="当前用户" :bordered="false">
      <a-typography-text type="secondary">
        <code>GET /api/v1/users/me</code>
      </a-typography-text>
      <a-descriptions size="small" bordered :column="1" style="margin-top: 12px">
        <a-descriptions-item label="ID">{{ auth.user.id }}</a-descriptions-item>
        <a-descriptions-item label="用户名">{{ auth.user.username }}</a-descriptions-item>
        <a-descriptions-item label="昵称">{{ auth.user.nickname }}</a-descriptions-item>
        <a-descriptions-item label="注册时间">{{ auth.user.createdAt }}</a-descriptions-item>
      </a-descriptions>
    </a-card>
  </div>
</template>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.hero {
  border-radius: 12px;
  background: linear-gradient(135deg, rgba(22, 119, 255, 0.08) 0%, rgba(0, 0, 0, 0) 50%);
}

.lede {
  margin-bottom: 16px !important;
}
</style>
