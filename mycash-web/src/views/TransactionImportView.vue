<script setup lang="ts">
import { CloudUploadOutlined, InboxOutlined } from '@ant-design/icons-vue'
import { message } from 'ant-design-vue'
import type { UploadChangeParam, UploadProps } from 'ant-design-vue'
import { ref } from 'vue'
import { useRouter } from 'vue-router'

import { getApiMessage } from '../lib/apiError'
import { importAlipayCsv, importWechatCsv } from '../lib/transactionsApi'
import type { ImportResultResponse } from '../types/api'

const router = useRouter()

const resultA = ref<ImportResultResponse | null>(null)
const resultW = ref<ImportResultResponse | null>(null)
const loadingA = ref(false)
const loadingW = ref(false)

const beforeAlipay: UploadProps['beforeUpload'] = () => false
const beforeWechat: UploadProps['beforeUpload'] = () => false

async function onAlipayChange(info: UploadChangeParam) {
  if (loadingA.value) return
  const f = info.file.originFileObj ?? info.file
  if (!(f instanceof File)) return
  resultA.value = null
  loadingA.value = true
  try {
    resultA.value = await importAlipayCsv(f)
    message.success(
      `支付宝：写入 ${resultA.value.imported} 条，重复 ${resultA.value.skippedDuplicate}，无效 ${resultA.value.skippedInvalid}`,
    )
  } catch (e) {
    message.error(getApiMessage(e))
  } finally {
    loadingA.value = false
  }
}

async function onWechatChange(info: UploadChangeParam) {
  if (loadingW.value) return
  const f = info.file.originFileObj ?? info.file
  if (!(f instanceof File)) return
  resultW.value = null
  loadingW.value = true
  try {
    resultW.value = await importWechatCsv(f)
    message.success(
      `微信：写入 ${resultW.value.imported} 条，重复 ${resultW.value.skippedDuplicate}，无效 ${resultW.value.skippedInvalid}`,
    )
  } catch (e) {
    message.error(getApiMessage(e))
  } finally {
    loadingW.value = false
  }
}
</script>

<template>
  <div class="page">
    <a-page-header title="导入账单" sub-title="选择文件后自动解析并写入后端">
      <template #extra>
        <a-button @click="router.push({ name: 'transactions' })">返回流水</a-button>
      </template>
    </a-page-header>

    <a-typography-paragraph type="secondary">
      支付宝与微信均支持 <strong>CSV</strong> 与 <strong>xlsx/xls</strong>；支付宝 CSV 可为 UTF-8 或 GBK。后端会识别表头行（前有说明文案无妨）。
    </a-typography-paragraph>

    <a-row :gutter="[24, 24]">
      <a-col :xs="24" :lg="12">
        <a-card title="支付宝" :bordered="false">
          <a-spin :spinning="loadingA" tip="导入中…">
            <a-upload-dragger
              name="file"
              accept=".csv,.xlsx,.xls,text/csv,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,application/vnd.ms-excel"
              :multiple="false"
              :before-upload="beforeAlipay"
              :show-upload-list="true"
              @change="onAlipayChange"
            >
              <p class="ant-upload-drag-icon">
                <InboxOutlined />
              </p>
              <p class="ant-upload-text">点击或拖拽 CSV / xlsx / xls 到此处</p>
              <p class="ant-upload-hint">选择文件后立即导入，不会把文件发到第三方</p>
            </a-upload-dragger>
          </a-spin>
          <template v-if="resultA">
            <a-divider />
            <a-descriptions size="small" :column="1" bordered>
              <a-descriptions-item label="写入">{{ resultA.imported }}</a-descriptions-item>
              <a-descriptions-item label="重复跳过">{{ resultA.skippedDuplicate }}</a-descriptions-item>
              <a-descriptions-item label="无效跳过">{{ resultA.skippedInvalid }}</a-descriptions-item>
            </a-descriptions>
            <a-alert
              v-if="resultA.errors.length"
              type="warning"
              show-icon
              message="提示"
              style="margin-top: 12px"
            >
              <template #description>
                <ul class="err-list">
                  <li v-for="(e, i) in resultA.errors" :key="i">{{ e }}</li>
                </ul>
              </template>
            </a-alert>
          </template>
        </a-card>
      </a-col>
      <a-col :xs="24" :lg="12">
        <a-card title="微信" :bordered="false">
          <a-spin :spinning="loadingW" tip="导入中…">
            <a-upload-dragger
              name="file"
              accept=".csv,.xlsx,.xls,text/csv,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,application/vnd.ms-excel"
              :multiple="false"
              :before-upload="beforeWechat"
              :show-upload-list="true"
              @change="onWechatChange"
            >
              <p class="ant-upload-drag-icon">
                <CloudUploadOutlined />
              </p>
              <p class="ant-upload-text">点击或拖拽 CSV / xlsx / xls 到此处</p>
              <p class="ant-upload-hint">微信支付默认导出 xlsx；亦支持 xls、UTF-8 CSV（可含 BOM）</p>
            </a-upload-dragger>
          </a-spin>
          <template v-if="resultW">
            <a-divider />
            <a-descriptions size="small" :column="1" bordered>
              <a-descriptions-item label="写入">{{ resultW.imported }}</a-descriptions-item>
              <a-descriptions-item label="重复跳过">{{ resultW.skippedDuplicate }}</a-descriptions-item>
              <a-descriptions-item label="无效跳过">{{ resultW.skippedInvalid }}</a-descriptions-item>
            </a-descriptions>
            <a-alert
              v-if="resultW.errors.length"
              type="warning"
              show-icon
              message="提示"
              style="margin-top: 12px"
            >
              <template #description>
                <ul class="err-list">
                  <li v-for="(e, i) in resultW.errors" :key="i">{{ e }}</li>
                </ul>
              </template>
            </a-alert>
          </template>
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

.err-list {
  margin: 0;
  padding-left: 18px;
}
</style>
