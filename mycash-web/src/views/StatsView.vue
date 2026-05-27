<script setup lang="ts">
import {
  GridComponent,
  LegendComponent,
  TitleComponent,
  TooltipComponent,
} from 'echarts/components'
import { use } from 'echarts/core'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import { CanvasRenderer } from 'echarts/renderers'
import type { EChartsOption } from 'echarts'
import { message } from 'ant-design-vue'
import type { TableColumnsType } from 'ant-design-vue'
import type { Dayjs } from 'dayjs'
import dayjs from 'dayjs'
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import VChart from 'vue-echarts'

import { getApiMessage } from '../lib/apiError'
import { fetchStatsByCategory, fetchStatsDayTransactions, fetchStatsOverview, fetchStatsTrend } from '../lib/statsApi'
import type {
  CategoryBreakdownResponse,
  StatsOverviewResponse,
  TransactionResponse,
  TrendSeriesResponse,
} from '../types/api'

use([
  CanvasRenderer,
  BarChart,
  LineChart,
  PieChart,
  GridComponent,
  TooltipComponent,
  LegendComponent,
  TitleComponent,
])

const router = useRouter()

const range = ref<[Dayjs, Dayjs]>([dayjs().subtract(89, 'day').startOf('day'), dayjs().endOf('day')])
const granularity = ref<'DAY' | 'WEEK' | 'MONTH' | 'YEAR'>('MONTH')
const trendDirection = ref<'EXPENSE' | 'INCOME'>('EXPENSE')
const pieDirection = ref<'EXPENSE' | 'INCOME'>('EXPENSE')
const calendarMonth = ref<Dayjs>(dayjs().startOf('month'))

const loading = ref(false)
const overview = ref<StatsOverviewResponse | null>(null)
const trend = ref<TrendSeriesResponse | null>(null)
const breakdown = ref<CategoryBreakdownResponse | null>(null)
const calendarTrend = ref<TrendSeriesResponse | null>(null)
const selectedDate = ref<string | null>(null)
const dayDrawerOpen = ref(false)
const dayLoading = ref(false)
const dayRows = ref<TransactionResponse[]>([])
const dayTotalElements = ref(0)

function rangeParams() {
  const [a, b] = range.value
  return {
    from: a.startOf('day').toISOString(),
    to: b.endOf('day').toISOString(),
  }
}

function monthParams(month = calendarMonth.value) {
  return {
    from: month.startOf('month').toISOString(),
    to: month.endOf('month').toISOString(),
  }
}

async function loadAll() {
  const q = rangeParams()
  const m = monthParams()
  loading.value = true
  try {
    const [o, t, c, cal] = await Promise.all([
      fetchStatsOverview(q),
      fetchStatsTrend({ ...q, granularity: granularity.value, direction: trendDirection.value }),
      fetchStatsByCategory({ ...q, direction: pieDirection.value }),
      fetchStatsTrend({ ...m, granularity: 'DAY', direction: 'EXPENSE' }),
    ])
    overview.value = o
    trend.value = t
    breakdown.value = c
    calendarTrend.value = cal
  } catch (e) {
    message.error(getApiMessage(e, '加载统计失败'))
    overview.value = null
    trend.value = null
    breakdown.value = null
    calendarTrend.value = null
  } finally {
    loading.value = false
  }
}

async function reloadTrendAndOverview() {
  const q = rangeParams()
  loading.value = true
  try {
    const [o, t] = await Promise.all([
      fetchStatsOverview(q),
      fetchStatsTrend({ ...q, granularity: granularity.value, direction: trendDirection.value }),
    ])
    overview.value = o
    trend.value = t
  } catch (e) {
    message.error(getApiMessage(e, '刷新趋势失败'))
  } finally {
    loading.value = false
  }
}

async function reloadBreakdown() {
  const q = rangeParams()
  loading.value = true
  try {
    breakdown.value = await fetchStatsByCategory({ ...q, direction: pieDirection.value })
  } catch (e) {
    message.error(getApiMessage(e, '刷新分类占比失败'))
  } finally {
    loading.value = false
  }
}

async function reloadCalendar() {
  const m = monthParams()
  loading.value = true
  try {
    calendarTrend.value = await fetchStatsTrend({ ...m, granularity: 'DAY', direction: 'EXPENSE' })
  } catch (e) {
    message.error(getApiMessage(e, '刷新月度日历失败'))
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void loadAll()
})

watch([granularity, trendDirection], () => {
  void reloadTrendAndOverview()
})

watch(pieDirection, () => {
  void reloadBreakdown()
})

watch(calendarMonth, () => {
  void reloadCalendar()
  selectedDate.value = null
  dayDrawerOpen.value = false
})

const trendOption = computed<EChartsOption>(() => {
  const s = trend.value?.series ?? []
  const isBar = granularity.value === 'DAY' || granularity.value === 'MONTH'
  const x = s.map((p) => p.period)
  const y = s.map((p) => Number(p.total))
  const dirLabel = trendDirection.value === 'EXPENSE' ? '支出' : '收入'
  if (isBar) {
    return {
      title: { text: `${dirLabel}趋势（柱状）`, left: 0 },
      tooltip: { trigger: 'axis' },
      grid: { left: 48, right: 24, top: 48, bottom: 48 },
      xAxis: { type: 'category', data: x, axisLabel: { rotate: x.length > 10 ? 35 : 0 } },
      yAxis: { type: 'value', scale: true },
      series: [{ type: 'bar', name: dirLabel, data: y, itemStyle: { color: '#0f766e' } }],
    }
  }
  return {
    title: { text: `${dirLabel}趋势（折线）`, left: 0 },
    tooltip: { trigger: 'axis' },
    grid: { left: 48, right: 24, top: 48, bottom: 48 },
    xAxis: { type: 'category', data: x },
    yAxis: { type: 'value', scale: true },
    series: [{ type: 'line', name: dirLabel, data: y, smooth: true, areaStyle: {}, color: '#0f766e' }],
  }
})

const pieOption = computed<EChartsOption>(() => {
  const slices = breakdown.value?.slices ?? []
  const data = slices.map((sl) => ({ name: sl.name, value: Number(sl.total) }))
  const dirLabel = pieDirection.value === 'EXPENSE' ? '支出' : '收入'
  return {
    title: { text: `${dirLabel}分类占比`, left: 0 },
    tooltip: { trigger: 'item', formatter: '{b}: ¥{c} ({d}%)' },
    legend: { type: 'scroll', orient: 'vertical', right: 0, top: 40 },
    series: [
      {
        type: 'pie',
        radius: ['36%', '68%'],
        center: ['42%', '55%'],
        data,
        emphasis: { itemStyle: { shadowBlur: 8, shadowOffsetX: 0, shadowColor: 'rgba(0,0,0,0.15)' } },
      },
    ],
  }
})

function money(n: number | undefined) {
  if (n == null || Number.isNaN(n)) return '—'
  return `¥${Number(n).toFixed(2)}`
}

const calendarSummary = computed(() => {
  const series = calendarTrend.value?.series ?? []
  const values = series.map((p) => Number(p.total)).filter((v) => Number.isFinite(v))
  const total = values.reduce((sum, v) => sum + v, 0)
  const activeDays = values.filter((v) => v !== 0).length
  const average = activeDays > 0 ? total / activeDays : 0
  const max = values.length ? Math.max(...values) : 0
  const maxPoint = series.find((p) => Number(p.total) === max)
  return { total, activeDays, average, max, maxDay: maxPoint?.period }
})

const calendarCells = computed(() => {
  const month = calendarMonth.value
  const start = month.startOf('month')
  const days = month.daysInMonth()
  const amountByDay = new Map((calendarTrend.value?.series ?? []).map((p) => [p.period, Number(p.total)]))
  const cells: Array<{ key: string; day: number | null; date?: string; amount?: number; level: number; isMax: boolean }> = []
  const maxAbs = Math.max(...Array.from(amountByDay.values()).map((v) => Math.abs(v)), 0)

  for (let i = 0; i < start.day(); i++) {
    cells.push({ key: `blank-${i}`, day: null, level: 0, isMax: false })
  }
  for (let d = 1; d <= days; d++) {
    const date = start.date(d).format('YYYY-MM-DD')
    const amount = amountByDay.get(date)
    const abs = Math.abs(amount ?? 0)
    const level = maxAbs > 0 && abs > 0 ? Math.max(1, Math.ceil((abs / maxAbs) * 4)) : 0
    cells.push({
      key: date,
      day: d,
      date,
      amount,
      level,
      isMax: amount != null && amount === calendarSummary.value.max && calendarSummary.value.max > 0,
    })
  }
  return cells
})

function dayAmount(amount: number | undefined) {
  if (amount == null || Math.abs(amount) < 0.005) return '-'
  return Number(amount).toFixed(2)
}

function effectiveAmount(row: TransactionResponse) {
  return row.flowType === 'REFUND' ? -row.amount : row.amount
}

const selectedDayAmount = computed(() => {
  if (!selectedDate.value) return undefined
  const cell = calendarCells.value.find((c) => c.date === selectedDate.value)
  return cell?.amount
})

const dayNetTotal = computed(() =>
  dayRows.value.reduce((sum, row) => sum + effectiveAmount(row), 0),
)

const dayDrawerWidth = computed(() =>
  typeof window === 'undefined' ? 960 : Math.min(960, Math.round(window.innerWidth * 0.92)),
)

async function onDayClick(date: string) {
  selectedDate.value = date
  dayDrawerOpen.value = true
  await loadDayTransactions()
}

async function loadDayTransactions() {
  if (!selectedDate.value) return
  dayLoading.value = true
  try {
    const res = await fetchStatsDayTransactions({
      date: selectedDate.value,
      direction: 'EXPENSE',
      page: 0,
      size: 100,
    })
    dayRows.value = res.content
    dayTotalElements.value = res.totalElements
  } catch (e) {
    message.error(getApiMessage(e, '加载当日流水失败'))
    dayRows.value = []
    dayTotalElements.value = 0
  } finally {
    dayLoading.value = false
  }
}

function fmtTime(iso: string) {
  try {
    return new Date(iso).toLocaleString()
  } catch {
    return iso
  }
}

function flowLabel(row: TransactionResponse) {
  if (row.flowType === 'REFUND') return '退款'
  if (row.direction === 'EXPENSE') return '支出'
  if (row.direction === 'INCOME') return '收入'
  if (row.direction === 'NEUTRAL') return '不计收支'
  return row.flowType || row.direction
}

function sourceLabel(source: string) {
  if (source === 'ALIPAY') return '支付宝'
  if (source === 'WECHAT') return '微信'
  if (source === 'MANUAL') return '手动'
  return source
}

function goEdit(id: number) {
  void router.push({ name: 'transactionEdit', params: { id } })
}

function fmtTimeShort(iso: string) {
  try {
    return dayjs(iso).format('HH:mm:ss')
  } catch {
    return iso
  }
}

function rowSummary(row: TransactionResponse) {
  const parts = [row.counterparty, row.description].filter(Boolean)
  return parts.length ? parts.join(' · ') : '—'
}

const dayColumns: TableColumnsType<TransactionResponse> = [
  { title: '归属时间', dataIndex: 'accountingTime', key: 'accountingTime', width: 96 },
  { title: '来源', dataIndex: 'source', key: 'source', width: 72 },
  { title: '类型', key: 'flowType', width: 64 },
  { title: '净额', key: 'netAmount', align: 'right', width: 88 },
  { title: '对方 / 说明', key: 'summary', ellipsis: true },
  { title: '操作', key: 'action', width: 64, fixed: 'right' },
]
</script>

<template>
  <div class="stats">
    <a-page-header title="统计分析" sub-title="Phase 2：汇总、趋势与分类占比（AI 分析后续接入）" />

    <a-card :bordered="false" class="filters">
      <a-space wrap align="center">
        <span class="label">时间范围</span>
        <a-range-picker v-model:value="range" style="min-width: 280px" />
        <a-button type="primary" :loading="loading" @click="loadAll">应用</a-button>
      </a-space>
    </a-card>

    <a-spin :spinning="loading">
      <a-row v-if="overview" :gutter="[16, 16]">
        <a-col :xs="24" :md="6">
          <a-statistic title="总支出" :value="overview.totalExpense" :precision="2" prefix="¥" />
          <div class="sub">笔数 {{ overview.expenseCount }}</div>
        </a-col>
        <a-col :xs="24" :md="6">
          <a-statistic title="总收入" :value="overview.totalIncome" :precision="2" prefix="¥" />
          <div class="sub">笔数 {{ overview.incomeCount }}</div>
        </a-col>
        <a-col :xs="24" :md="6">
          <a-statistic
            title="净额（收入−支出）"
            :value="overview.net"
            :precision="2"
            prefix="¥"
            :value-style="{ color: overview.net >= 0 ? '#0f766e' : '#cf1322' }"
          />
        </a-col>
        <a-col :xs="24" :md="6">
          <div class="hint muted">
            区间
            <div>{{ overview.from?.slice(0, 10) }} ~ {{ overview.to?.slice(0, 10) }}</div>
            <div class="tip">
              饼图按数据库字段 <code>category_id</code> 统计。此前导入的流水若未写分类会显示「未分类」；可在「编辑流水」里改分类，或
              <strong>重新导入</strong> 支付宝/微信账单（已按「交易分类 / 交易类型」自动映射到系统分类）。
            </div>
          </div>
        </a-col>
      </a-row>

      <a-card title="月度日历" :bordered="false" class="calendar-card">
        <template #extra>
          <a-space wrap>
            <a-date-picker v-model:value="calendarMonth" picker="month" format="YYYY年M月" :allow-clear="false" />
            <span class="muted">按净支出口径展示，退款会冲减原消费月；点击日期查看当日流水</span>
          </a-space>
        </template>
        <a-row :gutter="[16, 16]">
          <a-col :xs="24" :lg="16">
            <div class="calendar-weekdays">
              <span v-for="w in ['日', '一', '二', '三', '四', '五', '六']" :key="w">{{ w }}</span>
            </div>
            <div class="calendar-grid">
              <div
                v-for="cell in calendarCells"
                :key="cell.key"
                class="calendar-cell"
                :class="[
                  cell.day == null ? 'blank' : 'clickable',
                  cell.level ? `level-${cell.level}` : '',
                  cell.isMax ? 'max' : '',
                  cell.date === selectedDate ? 'selected' : '',
                ]"
                :role="cell.day != null ? 'button' : undefined"
                :tabindex="cell.day != null ? 0 : undefined"
                @click="cell.date && onDayClick(cell.date)"
                @keydown.enter="cell.date && onDayClick(cell.date)"
              >
                <template v-if="cell.day != null">
                  <div class="calendar-day">{{ cell.day }}</div>
                  <div class="calendar-amount">{{ dayAmount(cell.amount) }}</div>
                </template>
              </div>
            </div>
          </a-col>
          <a-col :xs="24" :lg="8">
            <div class="calendar-summary">
              <a-statistic title="本月净支出" :value="calendarSummary.total" :precision="2" prefix="¥" />
              <a-statistic title="有支出天数" :value="calendarSummary.activeDays" suffix="天" />
              <a-statistic title="日均支出" :value="calendarSummary.average" :precision="2" prefix="¥" />
              <div class="muted">
                最高支出日：
                <strong>{{ calendarSummary.maxDay || '暂无' }}</strong>
                <span v-if="calendarSummary.maxDay">，{{ money(calendarSummary.max) }}</span>
              </div>
            </div>
          </a-col>
        </a-row>
      </a-card>

      <a-row :gutter="[16, 16]" style="margin-top: 16px">
        <a-col :xs="24" :lg="14">
          <a-card title="趋势" :bordered="false">
            <a-space wrap style="margin-bottom: 12px">
              <a-select v-model:value="granularity" style="width: 120px">
                <a-select-option value="DAY">按日</a-select-option>
                <a-select-option value="WEEK">按周</a-select-option>
                <a-select-option value="MONTH">按月</a-select-option>
                <a-select-option value="YEAR">按年</a-select-option>
              </a-select>
              <a-segmented
                v-model:value="trendDirection"
                :options="[
                  { label: '支出', value: 'EXPENSE' },
                  { label: '收入', value: 'INCOME' },
                ]"
              />
              <span class="muted" v-if="trend">区间合计 {{ money(trend.seriesTotal) }}</span>
            </a-space>
            <v-chart v-if="trend && trend.series.length" class="chart" autoresize :option="trendOption" />
            <a-empty v-else description="暂无趋势数据" />
          </a-card>
        </a-col>
        <a-col :xs="24" :lg="10">
          <a-card title="分类占比" :bordered="false">
            <a-segmented
              v-model:value="pieDirection"
              :options="[
                { label: '支出', value: 'EXPENSE' },
                { label: '收入', value: 'INCOME' },
              ]"
              style="margin-bottom: 12px"
            />
            <v-chart v-if="breakdown && breakdown.slices.length" class="chart pie" autoresize :option="pieOption" />
            <a-empty v-else description="暂无分类数据" />
          </a-card>
        </a-col>
      </a-row>
    </a-spin>

    <a-drawer
      v-model:open="dayDrawerOpen"
      :title="selectedDate ? `${selectedDate} 流水明细` : '流水明细'"
      placement="right"
      :width="dayDrawerWidth"
      :body-style="{ padding: '12px 16px 16px', overflow: 'hidden' }"
      destroy-on-close
    >
      <div class="day-drawer">
        <div v-if="selectedDate" class="day-drawer-summary">
          <div class="day-stat">
            <span class="day-stat-label">日历净支出</span>
            <strong>{{ money(selectedDayAmount) }}</strong>
          </div>
          <div class="day-stat">
            <span class="day-stat-label">明细合计</span>
            <strong>{{ money(dayNetTotal) }}</strong>
          </div>
          <div class="day-stat muted">
            <span class="day-stat-label">笔数</span>
            <strong>{{ dayTotalElements }}</strong>
          </div>
        </div>
        <a-spin :spinning="dayLoading" class="day-drawer-spin">
          <a-table
            v-if="dayRows.length"
            class="day-table"
            :columns="dayColumns"
            :data-source="dayRows"
            :pagination="false"
            row-key="id"
            size="small"
            :scroll="{ y: 'calc(100vh - 188px)', x: 640 }"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'accountingTime'">
                <span class="time-cell" :title="fmtTime(record.accountingTime)">
                  {{ fmtTimeShort(record.accountingTime) }}
                </span>
              </template>
              <template v-else-if="column.key === 'source'">
                {{ sourceLabel(record.source) }}
              </template>
              <template v-else-if="column.key === 'flowType'">
                {{ flowLabel(record) }}
              </template>
              <template v-else-if="column.key === 'netAmount'">
                <span :class="effectiveAmount(record) >= 0 ? 'amount-expense' : 'amount-refund'">
                  {{ money(effectiveAmount(record)) }}
                </span>
              </template>
              <template v-else-if="column.key === 'summary'">
                <span class="summary-cell" :title="rowSummary(record)">{{ rowSummary(record) }}</span>
              </template>
              <template v-else-if="column.key === 'action'">
                <a-button type="link" size="small" class="action-link" @click="goEdit(record.id)">编辑</a-button>
              </template>
            </template>
          </a-table>
          <a-empty v-else-if="!dayLoading" description="当日暂无相关流水" />
        </a-spin>
      </div>
    </a-drawer>
  </div>
</template>

<style scoped>
.stats {
  width: 100%;
}

.filters {
  margin-bottom: 16px;
}

.label {
  color: rgba(0, 0, 0, 0.65);
}

.sub {
  margin-top: 8px;
  color: rgba(0, 0, 0, 0.45);
  font-size: 13px;
}

.hint {
  font-size: 13px;
}
.hint .tip {
  margin-top: 8px;
  font-size: 12px;
  color: rgba(0, 0, 0, 0.45);
}

.muted {
  color: rgba(0, 0, 0, 0.45);
  font-size: 13px;
}

.calendar-card {
  margin-top: 16px;
}

.calendar-weekdays,
.calendar-grid {
  display: grid;
  grid-template-columns: repeat(7, minmax(54px, 1fr));
  gap: 10px;
}

.calendar-weekdays {
  margin-bottom: 10px;
  color: rgba(0, 0, 0, 0.45);
  text-align: center;
  font-weight: 600;
}

.calendar-cell {
  min-height: 76px;
  border-radius: 18px;
  background: #f4f7fb;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  transition:
    background-color 0.2s ease,
    transform 0.2s ease;
}

.calendar-cell:not(.blank):hover {
  transform: translateY(-2px);
}

.calendar-cell.clickable {
  cursor: pointer;
}

.calendar-cell.selected {
  outline: 2px solid #0f766e;
  outline-offset: -2px;
}

.calendar-cell.blank {
  background: transparent;
}

.calendar-cell.level-1 {
  background: #edf5ff;
}

.calendar-cell.level-2 {
  background: #dcecff;
}

.calendar-cell.level-3 {
  background: #c9e1ff;
}

.calendar-cell.level-4 {
  background: #b5d6ff;
}

.calendar-cell.max {
  background: #ffd6d9;
}

.calendar-day {
  font-size: 18px;
  font-weight: 700;
  color: rgba(0, 0, 0, 0.82);
}

.calendar-amount {
  margin-top: 6px;
  color: rgba(0, 0, 0, 0.58);
  font-size: 13px;
}

.calendar-summary {
  display: grid;
  gap: 14px;
  height: 100%;
  align-content: center;
}

.day-drawer {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 108px);
  min-height: 360px;
}

.day-drawer-summary {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #f7f9fc;
}

.day-stat {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 13px;
}

.day-stat-label {
  color: rgba(0, 0, 0, 0.45);
  font-size: 12px;
}

.day-drawer-spin {
  flex: 1;
  min-height: 0;
}

.day-table {
  height: 100%;
}

.day-table :deep(.ant-table) {
  font-size: 13px;
}

.day-table :deep(.ant-table-thead > tr > th) {
  padding: 8px 10px;
  white-space: nowrap;
}

.day-table :deep(.ant-table-tbody > tr > td) {
  padding: 6px 10px;
}

.day-table :deep(.ant-table-body) {
  overflow-y: auto !important;
}

.time-cell,
.summary-cell {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.action-link {
  padding-inline: 0;
}

.amount-expense {
  color: #cf1322;
}

.amount-refund {
  color: #0f766e;
}

.chart {
  height: 360px;
  width: 100%;
}
.chart.pie {
  height: 400px;
}
</style>
