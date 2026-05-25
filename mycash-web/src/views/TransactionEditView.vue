<script setup lang="ts">
import { message } from 'ant-design-vue'
import type { Dayjs } from 'dayjs'
import dayjs from 'dayjs'
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getApiMessage } from '../lib/apiError'
import { fetchCategories } from '../lib/categoriesApi'
import { fetchTransaction, updateTransaction } from '../lib/transactionsApi'
import type { CategoryResponse } from '../types/api'

const route = useRoute()
const router = useRouter()
const id = computed(() => Number(route.params.id))

const loading = ref(true)
const error = ref('')
const txTime = ref<Dayjs | null>(null)
const categories = ref<CategoryResponse[]>([])
const form = reactive({
  direction: 'EXPENSE',
  amount: null as number | null,
  counterparty: '',
  description: '',
  status: '',
  categoryId: null as number | null,
})
const submitting = ref(false)
const originalCategoryId = ref<number | null>(null)

onMounted(async () => {
  loading.value = true
  error.value = ''
  try {
    const [r, cats] = await Promise.all([fetchTransaction(id.value), fetchCategories()])
    categories.value = cats
    txTime.value = dayjs(r.transactionTime)
    form.direction = r.direction
    form.amount = r.amount
    form.counterparty = r.counterparty ?? ''
    form.description = r.description ?? ''
    form.status = r.status ?? ''
    form.categoryId = r.categoryId ?? null
    originalCategoryId.value = r.categoryId ?? null
  } catch (e) {
    error.value = getApiMessage(e)
  } finally {
    loading.value = false
  }
})

async function onSubmit() {
  if (!txTime.value) {
    message.warning('请选择交易时间')
    return
  }
  if (form.amount == null || !Number.isFinite(form.amount) || form.amount < 0) {
    message.warning('金额无效')
    return
  }
  submitting.value = true
  try {
    const payload: Parameters<typeof updateTransaction>[1] = {
      transactionTime: txTime.value.toISOString(),
      direction: form.direction as 'INCOME' | 'EXPENSE' | 'NEUTRAL',
      amount: form.amount,
      counterparty: form.counterparty,
      description: form.description,
      status: form.status || undefined,
    }
    if (form.categoryId != null) {
      payload.categoryId = form.categoryId
    } else if (originalCategoryId.value != null) {
      payload.clearCategory = true
    }
    await updateTransaction(id.value, payload)
    message.success('已保存')
    await router.push({ name: 'transactions' })
  } catch (e) {
    message.error(getApiMessage(e))
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="wrap">
    <a-page-header title="编辑记录" @back="router.push({ name: 'transactions' })" />

    <a-spin :spinning="loading">
      <a-alert v-if="error" type="error" show-icon :message="error" style="margin-bottom: 16px" />
      <a-card v-else :bordered="false">
        <a-form layout="vertical" class="form" @submit.prevent="onSubmit">
          <a-form-item label="时间" required>
            <a-date-picker v-model:value="txTime" show-time format="YYYY-MM-DD HH:mm" style="width: 100%" />
          </a-form-item>
          <a-form-item label="方向" required>
            <a-select v-model:value="form.direction" style="width: 100%">
              <a-select-option value="EXPENSE">支出</a-select-option>
              <a-select-option value="INCOME">收入</a-select-option>
              <a-select-option value="NEUTRAL">不计收支</a-select-option>
            </a-select>
          </a-form-item>
          <a-form-item label="分类">
            <a-select
              v-model:value="form.categoryId"
              allow-clear
              placeholder="未分类"
              style="width: 100%"
              :options="categories.map((c) => ({ value: c.id, label: c.name }))"
            />
          </a-form-item>
          <a-form-item label="金额" required>
            <a-input-number v-model:value="form.amount" :min="0" :step="0.01" style="width: 100%" />
          </a-form-item>
          <a-form-item label="对方">
            <a-input v-model:value="form.counterparty" allow-clear />
          </a-form-item>
          <a-form-item label="说明">
            <a-input v-model:value="form.description" allow-clear />
          </a-form-item>
          <a-form-item label="状态">
            <a-input v-model:value="form.status" allow-clear placeholder="可选" />
          </a-form-item>
          <a-form-item>
            <a-space>
              <a-button @click="router.push({ name: 'transactions' })">取消</a-button>
              <a-button type="primary" html-type="submit" :loading="submitting">保存</a-button>
            </a-space>
          </a-form-item>
        </a-form>
      </a-card>
    </a-spin>
  </div>
</template>

<style scoped>
.wrap {
  max-width: 520px;
  margin: 0 auto;
}

.form :deep(.ant-form-item) {
  margin-bottom: 16px;
}
</style>
