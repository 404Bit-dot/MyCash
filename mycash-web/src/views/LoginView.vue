<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getApiMessage } from '../lib/apiError'
import { useAuthStore } from '../stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const form = reactive({
  username: '',
  password: '',
})

const submitting = ref(false)
const loginFailed = ref('')

async function onFinish() {
  loginFailed.value = ''
  submitting.value = true
  try {
    await auth.login({ username: form.username.trim(), password: form.password })
    const redir = route.query.redirect
    if (typeof redir === 'string' && redir.startsWith('/')) {
      await router.push(redir)
    } else {
      await router.push({ name: 'home' })
    }
  } catch (e) {
    loginFailed.value = getApiMessage(e)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="page">
    <a-card class="card" :bordered="false">
      <a-typography-title :level="3">登录</a-typography-title>
      <a-typography-paragraph type="secondary">使用已在后端注册的用户名与密码。</a-typography-paragraph>

      <a-form layout="vertical" :model="form" @finish="onFinish">
        <a-form-item label="用户名" name="username" :rules="[{ required: true, message: '请输入用户名' }]">
          <a-input v-model:value="form.username" size="large" autocomplete="username" />
        </a-form-item>
        <a-form-item label="密码" name="password" :rules="[{ required: true, message: '请输入密码' }]">
          <a-input-password v-model:value="form.password" size="large" autocomplete="current-password" />
        </a-form-item>
        <a-alert
          v-if="loginFailed"
          type="error"
          show-icon
          :message="loginFailed"
          closable
          style="margin-bottom: 16px"
          @close="loginFailed = ''"
        />
        <a-form-item>
          <a-button type="primary" html-type="submit" size="large" block :loading="submitting">登录</a-button>
        </a-form-item>
      </a-form>

      <a-typography-paragraph type="secondary" class="footer">
        还没有账号？
        <RouterLink to="/register">去注册</RouterLink>
      </a-typography-paragraph>
    </a-card>
  </div>
</template>

<style scoped>
.page {
  max-width: 400px;
  margin: 48px auto 0;
}

.card {
  border-radius: 12px;
  box-shadow:
    0 6px 16px 0 rgba(0, 0, 0, 0.08),
    0 3px 6px -4px rgba(0, 0, 0, 0.12);
}

.footer {
  margin-bottom: 0;
  margin-top: 8px;
}

.footer a {
  margin-left: 4px;
}
</style>
