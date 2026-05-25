<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { UserOutlined } from '@ant-design/icons-vue'
import zhCN from 'ant-design-vue/es/locale/zh_CN'

import { useAuthStore } from './stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const selectedKeys = computed(() => {
  const p = route.path
  if (p.startsWith('/transactions/import')) return ['/transactions/import']
  if (p.startsWith('/transactions')) return ['/transactions']
  if (p.startsWith('/stats')) return ['/stats']
  if (p.startsWith('/ai')) return ['/ai']
  if (p === '/login') return ['/login']
  if (p === '/register') return ['/register']
  return ['/']
})

function onMenuClick({ key }: { key: string | number }) {
  const k = String(key)
  if (k.startsWith('/')) {
    void router.push(k)
  }
}

function onUserMenuClick({ key }: { key: string | number }) {
  if (String(key) === 'logout') {
    auth.logout()
  }
}
</script>

<template>
  <a-config-provider :locale="zhCN">
    <a-layout class="app-shell">
      <a-layout-header class="app-header">
        <div class="brand" @click="router.push('/')">MyCash</div>
        <a-menu
          mode="horizontal"
          theme="dark"
          :selected-keys="selectedKeys"
          class="top-menu"
          @click="onMenuClick"
        >
          <a-menu-item key="/">首页</a-menu-item>
          <template v-if="!auth.isAuthenticated">
            <a-menu-item key="/login">登录</a-menu-item>
            <a-menu-item key="/register">注册</a-menu-item>
          </template>
          <template v-else>
            <a-menu-item key="/transactions">消费流水</a-menu-item>
            <a-menu-item key="/stats">统计分析</a-menu-item>
            <a-menu-item key="/ai">AI 分析</a-menu-item>
            <a-menu-item key="/transactions/import">导入 CSV</a-menu-item>
          </template>
        </a-menu>
        <div v-if="auth.isAuthenticated" class="header-user">
          <a-dropdown trigger="click">
            <a class="user-trigger" @click.prevent>
              <UserOutlined />
              <span class="user-name">{{ auth.user?.nickname || auth.user?.username }}</span>
            </a>
            <template #overlay>
              <a-menu @click="onUserMenuClick">
                <a-menu-item key="logout">退出登录</a-menu-item>
              </a-menu>
            </template>
          </a-dropdown>
        </div>
      </a-layout-header>
      <a-layout-content class="app-content">
        <div class="app-content-inner">
          <RouterView />
        </div>
      </a-layout-content>
    </a-layout>
  </a-config-provider>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
}

.app-header {
  display: flex;
  align-items: center;
  padding-inline: 24px;
  position: sticky;
  top: 0;
  z-index: 100;
}

.brand {
  color: #fff;
  font-weight: 700;
  font-size: 18px;
  letter-spacing: -0.02em;
  margin-right: 32px;
  cursor: pointer;
  white-space: nowrap;
}

.top-menu {
  flex: 1;
  min-width: 0;
  border-bottom: none !important;
  line-height: 64px;
}

.top-menu :deep(.ant-menu-item) {
  padding-inline: 16px;
}

.header-user {
  margin-left: 16px;
  flex-shrink: 0;
}

.user-trigger {
  color: rgba(255, 255, 255, 0.88);
  display: inline-flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
}

.user-name {
  max-width: 140px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-content {
  padding: 24px;
}

.app-content-inner {
  max-width: 1200px;
  margin: 0 auto;
}
</style>
