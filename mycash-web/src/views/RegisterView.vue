<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'

import { getApiMessage } from '../lib/apiError'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const auth = useAuthStore()

const form = reactive({
  username: '',
  password: '',
  nickname: '',
})

const submitting = ref(false)
const error = ref('')

const usernameHint = '3–64 位字母、数字或下划线'
const passwordHint = '8–72 位'

function validate(): string | null {
  if (!/^[a-zA-Z0-9_]{3,64}$/.test(form.username.trim())) {
    return `用户名须为 ${usernameHint}`
  }
  const pwd = form.password
  if (pwd.length < 8 || pwd.length > 72) {
    return `密码须为 ${passwordHint}`
  }
  const nick = form.nickname.trim()
  if (nick.length > 64) {
    return '昵称最多 64 字符'
  }
  return null
}

async function onFinish() {
  error.value = ''
  const v = validate()
  if (v) {
    error.value = v
    return
  }
  submitting.value = true
  try {
    const nicknameRaw = form.nickname.trim()
    await auth.register({
      username: form.username.trim(),
      password: form.password,
      ...(nicknameRaw ? { nickname: nicknameRaw } : {}),
    })
    await router.push({ name: 'home' })
  } catch (e) {
    error.value = getApiMessage(e)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="page">
    <a-card class="card" :bordered="false">
      <a-typography-title :level="3">注册</a-typography-title>
      <a-typography-paragraph type="secondary">创建账号后将自动登录并返回首页。</a-typography-paragraph>

      <a-form layout="vertical" :model="form" @finish="onFinish">
        <a-form-item
          label="用户名"
          name="username"
          :rules="[{ required: true, message: '请输入用户名' }]"
          :extra="usernameHint"
        >
          <a-input v-model:value="form.username" size="large" autocomplete="username" />
        </a-form-item>
        <a-form-item
          label="密码"
          name="password"
          :rules="[
            { required: true, message: '请输入密码' },
            { min: 8, max: 72, message: passwordHint },
          ]"
          :extra="passwordHint"
        >
          <a-input-password v-model:value="form.password" size="large" autocomplete="new-password" />
        </a-form-item>
        <a-form-item label="昵称（可选）" name="nickname">
          <a-input v-model:value="form.nickname" size="large" :maxlength="64" autocomplete="nickname" />
        </a-form-item>
        <a-alert v-if="error" type="error" show-icon :message="error" closable style="margin-bottom: 16px" @close="error = ''" />
        <a-form-item>
          <a-button type="primary" html-type="submit" size="large" block :loading="submitting">注册</a-button>
        </a-form-item>
      </a-form>

      <a-typography-paragraph type="secondary" class="footer">
        已有账号？
        <RouterLink to="/login">去登录</RouterLink>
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
