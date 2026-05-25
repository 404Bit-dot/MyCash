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
import type { Dayjs } from 'dayjs'
import dayjs from 'dayjs'
import { computed, onMounted, ref, watch } from 'vue'
import VChart from 'vue-echarts'

import { getApiMessage } from '../lib/apiError'
import { fetchStatsByCategory, fetchStatsOverview, fetchStatsTrend } from '../lib/statsApi'
import type { CategoryBreakdownResponse, StatsOverviewResponse, TrendSeriesResponse } from '../types/api'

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

const range = ref<[Dayjs, Dayjs]>([dayjs().subtract(89, 'day').startOf('day'), dayjs().endOf('day')])
const granularity = ref<'DAY' | 'WEEK' | 'MONTH' | 'YEAR'>('MONTH')
const trendDirection = ref<'EXPENSE' | 'INCOME'>('EXPENSE')
const pieDirection = ref<'EXPENSE' | 'INCOME'>('EXPENSE')

const loading = ref(false)
const overview = ref<StatsOverviewResponse | null>(null)
const trend = ref<TrendSeriesResponse | null>(null)
const breakdown = ref<CategoryBreakdownResponse | null>(null)

function rangeParams() {
  const [a, b] = range.value
  return {
    from: a.startOf('day').toISOString(),
    to: b.endOf('day').toISOString(),
  }
}

async function loadAll() {
  const q = rangeParams()
  loading.value = true
  try {
    const [o, t, c] = await Promise.all([
      fetchStatsOverview(q),
      fetchStatsTrend({ ...q, granularity: granularity.value, direction: trendDirection.value }),
      fetchStatsByCategory({ ...q, direction: pieDirection.value }),
    ])
    overview.value = o
    trend.value = t
    breakdown.value = c
  } catch (e) {
    message.error(getApiMessage(e, '加载统计失败'))
    overview.value = null
    trend.value = null
    breakdown.value = null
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

onMounted(() => {
  void loadAll()
})

watch([granularity, trendDirection], () => {
  void reloadTrendAndOverview()
})

watch(pieDirection, () => {
  void reloadBreakdown()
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

.chart {
  height: 360px;
  width: 100%;
}
.chart.pie {
  height: 400px;
}
</style>
