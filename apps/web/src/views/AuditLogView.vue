<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { TablePaginationConfig } from 'ant-design-vue'
import type { Dayjs } from 'dayjs'
import dayjs from 'dayjs'
import { RefreshCw, ScrollText, Search } from '@lucide/vue'
import {
  ApiError,
  auditLogApi,
  type OperationLogEntry,
} from '@/api/client'

const tableColumns = [
  { title: '时间', key: 'createdAt', width: 168 },
  { title: '操作人', key: 'username', width: 140 },
  { title: '资源', key: 'resource', width: 150 },
  { title: '业务单号', key: 'resourceNo', width: 190 },
  { title: '动作', key: 'action', width: 120 },
  { title: '结果', key: 'result', width: 96 },
  { title: '来源 IP', key: 'clientIp', width: 140 },
  { title: '追踪 ID', key: 'traceId', width: 220 },
  { title: '', key: 'detail', width: 72, align: 'right' as const },
]

const resourceOptions = [
  { label: '认证', value: 'AUTH' },
  { label: '用户', value: 'USER' },
  { label: '仓库', value: 'WAREHOUSE' },
  { label: '库位', value: 'LOCATION' },
  { label: '商品', value: 'PRODUCT' },
  { label: 'SKU', value: 'SKU' },
  { label: '供应商', value: 'SUPPLIER' },
  { label: '采购单', value: 'PURCHASE_ORDER' },
  { label: '库存调整', value: 'INVENTORY_ADJUSTMENT' },
  { label: '订单', value: 'ORDER' },
  { label: '订单导入', value: 'ORDER_IMPORT' },
  { label: '拣货任务', value: 'PICK_TASK' },
  { label: '发货单', value: 'SHIPMENT' },
]

const actionLabels: Record<string, string> = {
  LOGIN: '登录',
  CREATE: '新建',
  UPDATE: '编辑',
  SUBMIT: '提交',
  WITHDRAW: '撤回',
  APPROVE: '审核通过',
  REJECT: '驳回',
  CANCEL: '取消',
  RECEIVE: '收货',
  ALLOCATE: '库存分配',
  SIMULATE: '模拟建单',
  UPLOAD: '导入上传',
  START: '开始拣货',
  COMPLETE: '完成拣货',
}

const resourceLabels = new Map(
  resourceOptions.map((option) => [option.value, option.label]),
)

const logs = ref<OperationLogEntry[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(20)
const keyword = ref('')
const resourceFilter = ref<string | undefined>()
const resultFilter = ref<string | undefined>()
const dateRange = ref<[Dayjs, Dayjs] | undefined>()
const loading = ref(false)
const pageError = ref('')
const detailOpen = ref(false)
const activeLog = ref<OperationLogEntry | null>(null)

const pagination = computed<TablePaginationConfig>(() => ({
  current: page.value,
  pageSize: pageSize.value,
  total: total.value,
  showSizeChanger: true,
  pageSizeOptions: ['10', '20', '50'],
  showTotal: (count) => `共 ${count} 条日志`,
}))

const prettyDetail = computed(() => {
  const raw = activeLog.value?.detail
  if (!raw) return '（无明细）'
  try {
    return JSON.stringify(JSON.parse(raw), null, 2)
  } catch {
    return raw
  }
})

async function loadLogs(): Promise<void> {
  loading.value = true
  pageError.value = ''
  try {
    const result = await auditLogApi.list({
      keyword: keyword.value.trim(),
      resource: resourceFilter.value,
      result: resultFilter.value,
      from: dateRange.value?.[0].startOf('day').toISOString(),
      to: dateRange.value?.[1].endOf('day').toISOString(),
      page: page.value,
      pageSize: pageSize.value,
    })
    logs.value = result.items
    total.value = result.total
  } catch (error) {
    pageError.value = messageOf(error)
    logs.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function search(): void {
  page.value = 1
  void loadLogs()
}

function resetFilters(): void {
  keyword.value = ''
  resourceFilter.value = undefined
  resultFilter.value = undefined
  dateRange.value = undefined
  page.value = 1
  void loadLogs()
}

function handleTableChange(next: TablePaginationConfig): void {
  page.value = next.current || 1
  pageSize.value = next.pageSize || 20
  void loadLogs()
}

function openDetail(entry: OperationLogEntry): void {
  activeLog.value = entry
  detailOpen.value = true
}

function messageOf(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 401) return '会话已失效，请重新登录'
    if (error.status === 403) return '当前账号没有查看操作日志的权限'
    return error.message
  }
  return '无法连接服务，请检查 API 与数据库状态'
}

function formatTime(value: string): string {
  return dayjs(value).format('YYYY-MM-DD HH:mm:ss')
}

function resourceName(code: string): string {
  return resourceLabels.get(code) || code
}

function actionName(code: string): string {
  return actionLabels[code] || code
}

onMounted(() => {
  void loadLogs()
})
</script>

<template>
  <div class="audit-page">
    <header class="page-head">
      <div>
        <div class="page-kicker">
          <ScrollText :size="14" />
          系统管理
        </div>
        <h1 class="page-title">操作日志</h1>
        <p class="page-subtitle">
          记录关键业务动作的操作人、结果与追踪 ID，成功与失败均留痕。
        </p>
      </div>
      <a-tooltip title="刷新日志">
        <a-button aria-label="刷新日志" :loading="loading" @click="loadLogs">
          <template #icon><RefreshCw :size="15" /></template>
          刷新
        </a-button>
      </a-tooltip>
    </header>

    <a-alert
      v-if="pageError"
      class="page-alert"
      type="error"
      show-icon
      :message="pageError"
      closable
      @close="pageError = ''"
    />

    <section class="audit-surface">
      <div class="toolbar">
        <div class="toolbar-search">
          <a-input
            v-model:value="keyword"
            allow-clear
            placeholder="搜索操作人、单号或追踪 ID"
            @press-enter="search"
          >
            <template #prefix><Search :size="15" /></template>
          </a-input>
          <a-select
            v-model:value="resourceFilter"
            allow-clear
            placeholder="全部资源"
            class="resource-filter"
            :options="resourceOptions"
          />
          <a-select
            v-model:value="resultFilter"
            allow-clear
            placeholder="全部结果"
            class="result-filter"
            :options="[
              { label: '成功', value: 'SUCCEEDED' },
              { label: '失败', value: 'FAILED' },
            ]"
          />
          <a-range-picker
            v-model:value="dateRange"
            class="date-filter"
            :allow-clear="true"
          />
          <a-button type="primary" @click="search">查询</a-button>
          <a-button @click="resetFilters">重置</a-button>
        </div>
      </div>

      <a-table
        :columns="tableColumns"
        :data-source="logs"
        :loading="loading"
        :pagination="pagination"
        :scroll="{ x: 1180 }"
        row-key="id"
        size="middle"
        @change="handleTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'createdAt'">
            <span class="mono">{{ formatTime(record.createdAt) }}</span>
          </template>
          <template v-else-if="column.key === 'username'">
            <div class="actor-cell">
              <strong>{{ record.username || '未登录' }}</strong>
              <span v-if="record.userId" class="mono">#{{ record.userId }}</span>
            </div>
          </template>
          <template v-else-if="column.key === 'resource'">
            <span class="resource-name">{{ resourceName(record.resource) }}</span>
          </template>
          <template v-else-if="column.key === 'resourceNo'">
            <span class="mono">{{ record.resourceNo || '-' }}</span>
          </template>
          <template v-else-if="column.key === 'action'">
            {{ actionName(record.action) }}
          </template>
          <template v-else-if="column.key === 'result'">
            <a-tag :color="record.result === 'SUCCEEDED' ? 'success' : 'error'">
              {{ record.result === 'SUCCEEDED' ? '成功' : '失败' }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'clientIp'">
            <span class="mono">{{ record.clientIp || '-' }}</span>
          </template>
          <template v-else-if="column.key === 'traceId'">
            <span class="mono trace-cell">{{ record.traceId || '-' }}</span>
          </template>
          <template v-else-if="column.key === 'detail'">
            <a-button type="link" size="small" @click="openDetail(record)">
              详情
            </a-button>
          </template>
        </template>
        <template #emptyText>
          <div class="empty-state">
            <ScrollText :size="22" />
            <span>没有符合条件的操作日志</span>
          </div>
        </template>
      </a-table>
    </section>

    <a-drawer
      v-model:open="detailOpen"
      title="日志明细"
      width="min(560px, 100vw)"
      destroy-on-close
    >
      <template v-if="activeLog">
        <dl class="detail-meta">
          <dt>时间</dt>
          <dd class="mono">{{ formatTime(activeLog.createdAt) }}</dd>
          <dt>操作人</dt>
          <dd>{{ activeLog.username || '未登录' }}</dd>
          <dt>资源</dt>
          <dd>{{ resourceName(activeLog.resource) }} · {{ actionName(activeLog.action) }}</dd>
          <dt>业务单号</dt>
          <dd class="mono">{{ activeLog.resourceNo || '-' }}</dd>
          <dt>结果</dt>
          <dd>
            <a-tag :color="activeLog.result === 'SUCCEEDED' ? 'success' : 'error'">
              {{ activeLog.result === 'SUCCEEDED' ? '成功' : '失败' }}
            </a-tag>
          </dd>
          <dt>来源 IP</dt>
          <dd class="mono">{{ activeLog.clientIp || '-' }}</dd>
          <dt>追踪 ID</dt>
          <dd class="mono wrap">{{ activeLog.traceId || '-' }}</dd>
        </dl>

        <div class="detail-block">
          <div class="detail-block-title">请求快照</div>
          <pre class="detail-json">{{ prettyDetail }}</pre>
        </div>
      </template>
    </a-drawer>
  </div>
</template>

<style scoped>
.audit-page {
  width: min(100%, 1480px);
  margin: 0 auto;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 22px;
}

.page-kicker {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 6px;
  color: var(--brand-700);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.08em;
}

.page-alert {
  margin-bottom: 16px;
}

.audit-surface {
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: 7px;
  background: var(--surface);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 16px 18px;
  border-bottom: 1px solid var(--line);
}

.toolbar-search {
  display: flex;
  width: 100%;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.toolbar-search :deep(.ant-input-affix-wrapper) {
  max-width: 280px;
}

.resource-filter {
  width: 150px;
}

.result-filter {
  width: 118px;
}

.date-filter {
  width: 250px;
}

.actor-cell {
  display: grid;
  gap: 1px;
}

.actor-cell strong {
  color: var(--ink-900);
  font-size: 13px;
  font-weight: 600;
}

.actor-cell span {
  color: var(--ink-500);
  font-size: 11px;
}

.resource-name {
  color: var(--ink-800);
  font-size: 13px;
}

.trace-cell {
  display: inline-block;
  max-width: 200px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.empty-state {
  display: grid;
  place-items: center;
  gap: 8px;
  padding: 34px 0;
  color: var(--ink-500);
  font-size: 12px;
}

.detail-meta {
  display: grid;
  grid-template-columns: 88px minmax(0, 1fr);
  gap: 10px 14px;
  margin: 0 0 20px;
}

.detail-meta dt {
  color: var(--ink-500);
  font-size: 12px;
}

.detail-meta dd {
  margin: 0;
  color: var(--ink-900);
  font-size: 13px;
  word-break: break-all;
}

.detail-block-title {
  margin-bottom: 8px;
  color: var(--ink-700);
  font-size: 12px;
  font-weight: 600;
}

.detail-json {
  margin: 0;
  padding: 14px;
  overflow: auto;
  max-height: 60vh;
  border: 1px solid var(--line);
  border-radius: 6px;
  background: var(--surface-muted, #f7f8fa);
  color: var(--ink-800);
  font-size: 12px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-all;
}

@media (max-width: 820px) {
  .toolbar-search {
    width: 100%;
  }

  .toolbar-search :deep(.ant-input-affix-wrapper) {
    max-width: none;
    flex: 1 1 100%;
  }
}

@media (max-width: 640px) {
  .page-head {
    display: grid;
  }

  .date-filter {
    width: 100%;
  }
}
</style>
