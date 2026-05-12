<script setup lang="ts">
import { ExclamationCircleOutlined } from '@ant-design/icons-vue'
import { Modal, message } from 'ant-design-vue'
import type { TableColumnsType } from 'ant-design-vue'
import type { Dayjs } from 'dayjs'
import dayjs from 'dayjs'
import { computed, createVNode, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'

import { getApiMessage } from '../lib/apiError'
import { createTransaction, deleteTransaction, fetchTransactions } from '../lib/transactionsApi'
import type { CreateTransactionRequest, TransactionResponse } from '../types/api'

const router = useRouter()

const loading = ref(false)
const error = ref('')
const page = ref(0)
const size = ref(20)
const total = ref(0)
const rows = ref<TransactionResponse[]>([])

const filters = reactive({
  source: undefined as string | undefined,
  direction: undefined as string | undefined,
  from: '',
  to: '',
  q: '',
})

const filterRange = ref<[Dayjs, Dayjs] | null>(null)

const quickTime = ref<Dayjs>(dayjs())
const quick = reactive({
  direction: 'EXPENSE' as CreateTransactionRequest['direction'],
  amount: null as number | null,
  counterparty: '',
  description: '',
  submitting: false,
})

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size.value)))

const columns: TableColumnsType<TransactionResponse> = [
  { title: '时间', dataIndex: 'transactionTime', key: 'transactionTime', width: 176 },
  { title: '来源', dataIndex: 'source', key: 'source', width: 92 },
  { title: '方向', dataIndex: 'direction', key: 'direction', width: 100 },
  { title: '金额', dataIndex: 'amount', key: 'amount', align: 'right', width: 120 },
  { title: '对方', dataIndex: 'counterparty', key: 'counterparty', ellipsis: true },
  { title: '说明', dataIndex: 'description', key: 'description', ellipsis: true },
  { title: '操作', key: 'action', fixed: 'right', width: 136 },
]

function dirLabel(d: string) {
  if (d === 'INCOME') return '收入'
  if (d === 'EXPENSE') return '支出'
  if (d === 'NEUTRAL') return '不计收支'
  return d
}

function dirColor(d: string) {
  if (d === 'INCOME') return 'green'
  if (d === 'EXPENSE') return 'red'
  return 'default'
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await fetchTransactions({
      page: page.value,
      size: size.value,
      source: filters.source || undefined,
      direction: filters.direction || undefined,
      from: filters.from || undefined,
      to: filters.to || undefined,
      q: filters.q || undefined,
    })
    rows.value = res.content
    total.value = res.totalElements
  } catch (e) {
    error.value = getApiMessage(e)
    rows.value = []
  } finally {
    loading.value = false
  }
}

async function applyFilters() {
  if (filterRange.value?.[0] && filterRange.value?.[1]) {
    filters.from = filterRange.value[0].toISOString()
    filters.to = filterRange.value[1].toISOString()
  } else {
    filters.from = ''
    filters.to = ''
  }
  page.value = 0
  await load()
}

function clearFilters() {
  filterRange.value = null
  filters.source = undefined
  filters.direction = undefined
  filters.from = ''
  filters.to = ''
  filters.q = ''
  page.value = 0
  void load()
}

function onPageChange(p: number, ps?: number) {
  page.value = p - 1
  if (ps != null && ps !== size.value) {
    size.value = ps
  }
  void load()
}

function onDelete(id: number) {
  Modal.confirm({
    title: '确定删除这条记录？',
    icon: createVNode(ExclamationCircleOutlined),
    content: '删除后无法恢复。',
    okType: 'danger',
    async onOk() {
      try {
        await deleteTransaction(id)
        message.success('已删除')
        await load()
      } catch (e) {
        message.error(getApiMessage(e))
        throw e
      }
    },
  })
}

async function submitQuick() {
  if (quick.amount == null || !Number.isFinite(quick.amount) || quick.amount < 0) {
    message.warning('请输入有效金额')
    return
  }
  quick.submitting = true
  try {
    await createTransaction({
      transactionTime: quickTime.value.toISOString(),
      direction: quick.direction,
      amount: quick.amount,
      counterparty: quick.counterparty || undefined,
      description: quick.description || undefined,
    })
    message.success('已保存')
    quick.amount = null
    quick.counterparty = ''
    quick.description = ''
    await load()
  } catch (e) {
    message.error(getApiMessage(e))
  } finally {
    quick.submitting = false
  }
}

function fmtTime_iso(iso: string) {
  try {
    return new Date(iso).toLocaleString()
  } catch {
    return iso
  }
}

function fmtMoney(n: number) {
  return n.toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

onMounted(() => {
  quickTime.value = dayjs()
  void load()
})
</script>

<template>
  <div class="page">
    <a-page-header title="消费流水" sub-title="筛选、记账与导入">
      <template #extra>
        <a-button type="primary" @click="router.push({ name: 'transactionImport' })">导入 CSV</a-button>
      </template>
    </a-page-header>

    <a-card title="记一笔" class="block-card" :bordered="false">
      <a-form layout="vertical" class="quick-form" @submit.prevent="submitQuick">
        <a-row :gutter="[16, 8]">
          <a-col :xs="24" :sm="12" :md="8">
            <a-form-item label="时间" required>
              <a-date-picker v-model:value="quickTime" show-time format="YYYY-MM-DD HH:mm" style="width: 100%" />
            </a-form-item>
          </a-col>
          <a-col :xs="24" :sm="12" :md="8">
            <a-form-item label="方向" required>
              <a-select v-model:value="quick.direction" style="width: 100%">
                <a-select-option value="EXPENSE">支出</a-select-option>
                <a-select-option value="INCOME">收入</a-select-option>
                <a-select-option value="NEUTRAL">不计收支</a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
          <a-col :xs="24" :sm="12" :md="8">
            <a-form-item label="金额" required>
              <a-input-number v-model:value="quick.amount" :min="0" :step="0.01" :precision="2" style="width: 100%" placeholder="0.00" />
            </a-form-item>
          </a-col>
          <a-col :xs="24" :sm="12" :md="8">
            <a-form-item label="对方">
              <a-input v-model:value="quick.counterparty" allow-clear placeholder="可选" />
            </a-form-item>
          </a-col>
          <a-col :xs="24" :sm="12" :md="16">
            <a-form-item label="说明">
              <a-input v-model:value="quick.description" allow-clear placeholder="可选" />
            </a-form-item>
          </a-col>
          <a-col :xs="24">
            <a-form-item>
              <a-space>
                <a-button type="primary" html-type="submit" :loading="quick.submitting">保存</a-button>
              </a-space>
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
    </a-card>

    <a-card title="筛选" class="block-card" :bordered="false">
      <a-space direction="vertical" style="width: 100%" :size="12">
        <a-space wrap :size="12">
          <a-select v-model:value="filters.source" allow-clear placeholder="来源" style="width: 140px">
            <a-select-option value="MANUAL">手动</a-select-option>
            <a-select-option value="ALIPAY">支付宝</a-select-option>
            <a-select-option value="WECHAT">微信</a-select-option>
          </a-select>
          <a-select v-model:value="filters.direction" allow-clear placeholder="方向" style="width: 140px">
            <a-select-option value="EXPENSE">支出</a-select-option>
            <a-select-option value="INCOME">收入</a-select-option>
            <a-select-option value="NEUTRAL">不计收支</a-select-option>
          </a-select>
          <a-range-picker v-model:value="filterRange" show-time format="YYYY-MM-DD HH:mm" style="width: 100%; max-width: 380px" />
          <a-input-search v-model:value="filters.q" allow-clear placeholder="对方 / 说明 / 单号" style="width: 220px" @search="applyFilters" />
          <a-button type="primary" @click="applyFilters">应用</a-button>
          <a-button @click="clearFilters">重置</a-button>
        </a-space>
        <div class="hint">共约 {{ totalPages }} 页（每页 {{ size }} 条），当前第 {{ page + 1 }} 页</div>
      </a-space>
    </a-card>

    <a-alert v-if="error" type="error" show-icon :message="error" closable @close="error = ''" class="block-card" />

    <a-card :bordered="false" class="block-card table-card">
      <a-table
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="false"
        row-key="id"
        :scroll="{ x: 960 }"
        size="middle"
      >
        <template #bodyCell="{ column, record, text }">
          <template v-if="column.key === 'transactionTime'">
            {{ fmtTime_iso(String(text)) }}
          </template>
          <template v-else-if="column.key === 'direction'">
            <a-tag :color="dirColor(record.direction)">{{ dirLabel(record.direction) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'amount'">
            {{ fmtMoney(record.amount) }}
          </template>
          <template v-else-if="column.key === 'counterparty'">
            {{ record.counterparty ?? '—' }}
          </template>
          <template v-else-if="column.key === 'description'">
            {{ record.description ?? '—' }}
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a-button type="link" size="small" @click="router.push({ name: 'transactionEdit', params: { id: record.id } })">编辑</a-button>
              <a-button type="link" danger size="small" @click="onDelete(record.id)">删除</a-button>
            </a-space>
          </template>
        </template>
        <template #emptyText>
          <a-empty description="暂无数据，可先记一笔或导入 CSV" />
        </template>
      </a-table>
      <div v-if="total > 0" class="pager">
        <a-pagination
          :current="page + 1"
          :page-size="size"
          :total="total"
          :show-size-changer="true"
          :page-size-options="['10', '20', '50', '100']"
          show-quick-jumper
          :show-total="(totalCount: number) => `共 ${totalCount} 条`"
          @change="onPageChange"
        />
      </div>
    </a-card>
  </div>
</template>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.block-card {
  border-radius: 8px;
}

.table-card :deep(.ant-card-body) {
  padding-top: 8px;
}

.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}

.hint {
  font-size: 12px;
  color: rgba(0, 0, 0, 0.45);
}

.quick-form :deep(.ant-form-item) {
  margin-bottom: 8px;
}
</style>
