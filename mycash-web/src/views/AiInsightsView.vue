<script setup lang="ts">
import { message } from 'ant-design-vue'
import dayjs, { type Dayjs } from 'dayjs'
import { ref } from 'vue'
import { useRouter } from 'vue-router'

import { fetchMonthlyAiReport, postAiChat } from '../lib/aiApi'
import { getApiMessage } from '../lib/apiError'
import type { AiAnalysisMode, AiChatResponse, MonthlyAiReportResponse } from '../types/api'

const router = useRouter()

const reportMonth = ref<Dayjs>(dayjs().subtract(1, 'month'))
const reportMode = ref<AiAnalysisMode>('FAST')
const reportLoading = ref(false)
const report = ref<MonthlyAiReportResponse | null>(null)

const chatMonth = ref<Dayjs | undefined>(undefined)
const chatMode = ref<AiAnalysisMode>('FAST')
const chatText = ref('')
const chatLoading = ref(false)
const chatReply = ref<AiChatResponse | null>(null)

const modeSegOptions = [
  { label: '快速（Flash）', value: 'FAST' as const },
  { label: '深度（Pro）', value: 'DEEP' as const },
]

async function runMonthlyReport() {
  const m = reportMonth.value.format('YYYY-MM')
  report.value = null
  reportLoading.value = true
  try {
    report.value = await fetchMonthlyAiReport(m, reportMode.value)
    message.success('已生成简报')
  } catch (e) {
    message.error(getApiMessage(e))
  } finally {
    reportLoading.value = false
  }
}

async function runChat() {
  const msg = chatText.value.trim()
  if (!msg) {
    message.warning('请输入问题')
    return
  }
  chatReply.value = null
  chatLoading.value = true
  try {
    chatReply.value = await postAiChat({
      message: msg,
      contextMonth: chatMonth.value ? chatMonth.value.format('YYYY-MM') : undefined,
      mode: chatMode.value,
    })
    message.success('已回复')
  } catch (e) {
    message.error(getApiMessage(e))
  } finally {
    chatLoading.value = false
  }
}
</script>

<template>
  <div class="page">
    <a-page-header title="AI 分析" sub-title="基于已有账单统计生成简报与问答（需后端配置 OPENAI_API_KEY）">
      <template #extra>
        <a-button @click="router.push({ name: 'stats' })">统计分析</a-button>
      </template>
    </a-page-header>

    <a-alert
      type="info"
      show-icon
      message="说明"
      description="简报与问答仅使用系统内汇总数据。快速模式使用 Flash 模型、篇幅更短；深度模式使用 Pro 模型、分析更细。未配置 API Key 时接口返回 503。"
      style="margin-bottom: 16px"
    />

    <a-row :gutter="[24, 24]">
      <a-col :xs="24" :lg="14">
        <a-card title="月度消费简报" :bordered="false">
          <a-space direction="vertical" style="width: 100%" :size="16">
            <div>
              <div class="label" style="margin-bottom: 8px">分析方式</div>
              <a-segmented v-model:value="reportMode" :options="modeSegOptions" block />
            </div>
            <a-space wrap>
              <span class="label">月份</span>
              <a-date-picker v-model:value="reportMonth" picker="month" format="YYYY-MM" />
              <a-button type="primary" :loading="reportLoading" @click="runMonthlyReport">
                生成简报
              </a-button>
            </a-space>
            <a-spin :spinning="reportLoading" tip="模型生成中…">
              <template v-if="report">
                <a-typography-text type="secondary" style="display: block; margin-bottom: 8px">
                  {{ report.analysisMode }} · {{ report.modelUsed }} · 完成 {{ report.generatedAt }} · 开始
                  {{ report.generationStartedAt }} · 摘要{{ report.digestBuildDurationMs }}ms · 模型
                  {{ report.llmDurationMs }}ms · 合计 {{ report.totalDurationMs }}ms
                </a-typography-text>
                <div class="prose">{{ report.content }}</div>
                <a-typography-text type="secondary" class="disclaimer">{{ report.disclaimer }}</a-typography-text>
              </template>
              <a-empty v-else description="选择月份与分析方式后点击「生成简报」" />
            </a-spin>
          </a-space>
        </a-card>
      </a-col>
      <a-col :xs="24" :lg="10">
        <a-card title="财务问答" :bordered="false">
          <a-space direction="vertical" style="width: 100%" :size="12">
            <div>
              <div class="label" style="margin-bottom: 8px">分析方式</div>
              <a-segmented v-model:value="chatMode" :options="modeSegOptions" block />
            </div>
            <div>
              <div class="label" style="margin-bottom: 6px">可选：带上某月统计摘要</div>
              <a-date-picker
                v-model:value="chatMonth"
                picker="month"
                format="YYYY-MM"
                placeholder="不选则仅一般性回答"
                style="width: 100%"
                allow-clear
              />
            </div>
            <a-textarea
              v-model:value="chatText"
              placeholder="例如：上个月餐饮占比是否过高？有什么省钱建议？"
              :rows="5"
              :maxlength="4000"
              show-count
            />
            <a-button type="primary" block :loading="chatLoading" @click="runChat">发送</a-button>
            <a-spin :spinning="chatLoading">
              <template v-if="chatReply">
                <a-typography-text type="secondary" style="display: block; margin-bottom: 8px">
                  {{ chatReply.analysisMode }} · {{ chatReply.modelUsed }} · 完成
                  {{ chatReply.generatedAt }} · 开始 {{ chatReply.generationStartedAt }} · 摘要
                  {{ chatReply.digestBuildDurationMs }}ms · 模型 {{ chatReply.llmDurationMs }}ms · 合计
                  {{ chatReply.totalDurationMs }}ms
                </a-typography-text>
                <div class="prose reply">{{ chatReply.reply }}</div>
                <a-typography-text type="secondary" class="disclaimer">{{
                  chatReply.disclaimer
                }}</a-typography-text>
              </template>
            </a-spin>
          </a-space>
        </a-card>
      </a-col>
    </a-row>
  </div>
</template>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.label {
  color: rgba(0, 0, 0, 0.65);
  font-size: 14px;
}

.prose {
  white-space: pre-wrap;
  line-height: 1.65;
  font-size: 15px;
  color: rgba(0, 0, 0, 0.88);
}

.prose.reply {
  padding: 12px;
  background: #fafafa;
  border-radius: 8px;
  border: 1px solid #f0f0f0;
}

.disclaimer {
  display: block;
  margin-top: 12px;
  font-size: 12px;
}
</style>
