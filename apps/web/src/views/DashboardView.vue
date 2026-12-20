<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import dayjs from 'dayjs'
import {
  Activity,
  Boxes,
  CircleAlert,
  CircleCheck,
  Clock3,
  Database,
  Layers3,
  RefreshCw,
  Server,
  ShieldCheck,
  ShoppingCart,
  Warehouse,
} from '@lucide/vue'
import { ApiError, systemApi, type SystemStatus } from '@/api/client'
import { useSessionStore } from '@/stores/session'

const router = useRouter()
const session = useSessionStore()
const status = ref<SystemStatus | null>(null)
const statusLoading = ref(false)
const statusError = ref('')
const latencyMs = ref<number | null>(null)
const lastCheckedAt = ref('')
let pollTimer: number | undefined

const today = dayjs().format('YYYY年M月D日 dddd')
const roleLabels: Record<string, string> = {
  ADMIN: '系统管理员',
  PURCHASER: '采购员',
  WAREHOUSE_OPERATOR: '仓库操作员',
}
const roleText = computed(
  () => roleLabels[session.primaryRole] || session.primaryRole || '未分配',
)
const systemState = computed(() =>
  status.value?.status === 'UP'
    ? '全部正常'
    : status.value
      ? '部分异常'
      : '检查中',
)
const componentRows = computed(() => {
  const components = status.value?.components || {}
  return [
    { key: 'api', label: 'API 服务', icon: Server },
    { key: 'postgres', label: 'PostgreSQL', icon: Database },
    { key: 'redis', label: 'Redis', icon: Layers3 },
    { key: 'rabbitmq', label: 'RabbitMQ', icon: Activity },
  ].map((item) => ({
    ...item,
    state: components[item.key] || 'UNKNOWN',
  }))
})

const moduleRows = [
  {
    key: 'auth',
    module: '认证与权限',
    scope: '登录、会话、角色权限数据',
    status: '已接入',
    path: '/',
    icon: ShieldCheck,
    permission: '',
  },
  {
    key: 'master-data',
    module: '主数据',
    scope: '组织、仓库、库位、商品、SKU、供应商',
    status: '已接入',
    path: '/master-data',
    icon: Boxes,
    permission: 'menu:masterdata',
  },
  {
    key: 'procurement',
    module: '采购管理',
    scope: '采购单、审核、分批收货、库位上架',
    status: '已接入',
    path: '/procurement',
    icon: ShoppingCart,
    permission: 'menu:procurement',
  },
  {
    key: 'inventory',
    module: '库存管理',
    scope: '库存余额、流水、占用与调整',
    status: '已接入',
    path: '/inventory',
    icon: Warehouse,
    permission: 'menu:inventory',
  },
  {
    key: 'orders',
    module: '订单管理',
    scope: '手工订单、模拟渠道、CSV 导入、库存分配',
    status: '已接入',
    path: '/orders',
    icon: ShoppingCart,
    permission: 'menu:orders',
  },
  {
    key: 'fulfillment',
    module: '履约管理',
    scope: '拣货、复核、发货、物流回填',
    status: '已接入',
    path: '/fulfillment',
    icon: Warehouse,
    permission: 'menu:fulfillment',
  },
]

const visibleModuleRows = computed(() =>
  moduleRows.filter(
    (item) => !item.permission || session.hasPermission(item.permission),
  ),
)
const visibleModuleCount = computed(() =>
  String(visibleModuleRows.value.length).padStart(2, '0'),
)

const moduleColumns = [
  { title: '业务模块', dataIndex: 'module', key: 'module', width: 170 },
  { title: '当前范围', dataIndex: 'scope', key: 'scope' },
  { title: '接入状态', dataIndex: 'status', key: 'status', width: 110 },
  { title: '', key: 'action', width: 76, align: 'right' as const },
]

async function loadStatus(): Promise<void> {
  if (statusLoading.value) return
  statusLoading.value = true
  statusError.value = ''
  const started = performance.now()

  try {
    status.value = await systemApi.status()
    latencyMs.value = Math.max(1, Math.round(performance.now() - started))
    lastCheckedAt.value = dayjs(status.value.checkedAt).format('HH:mm:ss')
  } catch (error) {
    status.value = null
    statusError.value =
      error instanceof ApiError ? error.message : '无法连接 API 服务'
  } finally {
    statusLoading.value = false
  }
}

function openModule(path: string): void {
  void router.push(path)
}

onMounted(() => {
  void loadStatus()
  pollTimer = window.setInterval(() => void loadStatus(), 30000)
})

onBeforeUnmount(() => {
  if (pollTimer) window.clearInterval(pollTimer)
})
</script>

<template>
  <div class="dashboard">
    <header class="page-head">
      <div>
        <h1 class="page-title">运营工作台</h1>
        <p class="page-subtitle">{{ today }} · 单组织 · 单仓模式</p>
      </div>
      <div class="head-actions">
        <span class="environment-label">
          <span
            class="environment-state"
            :class="{ degraded: status?.status === 'DEGRADED' }"
          />
          Docker 本地环境
        </span>
        <a-button :loading="statusLoading" @click="loadStatus">
          <template #icon><RefreshCw :size="15" /></template>
          刷新状态
        </a-button>
      </div>
    </header>

    <section class="summary-band" aria-label="系统摘要">
      <article class="summary-cell">
        <div class="summary-icon"><Activity :size="18" /></div>
        <div>
          <span>系统状态</span>
          <strong>{{ systemState }}</strong>
        </div>
        <small class="mono">{{ lastCheckedAt || '--:--:--' }}</small>
      </article>
      <article class="summary-cell">
        <div class="summary-icon"><ShieldCheck :size="18" /></div>
        <div>
          <span>当前身份</span>
          <strong>{{ session.user?.displayName }}</strong>
        </div>
        <small>{{ roleText }}</small>
      </article>
      <article class="summary-cell">
        <div class="summary-icon"><Clock3 :size="18" /></div>
        <div>
          <span>API 响应</span>
          <strong>{{ latencyMs ? `${latencyMs} ms` : '检查中' }}</strong>
        </div>
        <small>实时请求</small>
      </article>
      <article class="summary-cell">
        <div class="summary-icon"><Layers3 :size="18" /></div>
        <div>
          <span>业务边界</span>
          <strong>单仓闭环</strong>
        </div>
        <small>首版范围</small>
      </article>
    </section>

    <div class="dashboard-grid">
      <section class="content-panel module-panel">
        <div class="panel-head">
          <div>
            <h2 class="section-title">业务模块</h2>
            <p class="section-caption">当前代码实现进度与后续业务入口</p>
          </div>
          <span class="panel-count mono">{{ visibleModuleCount }}</span>
        </div>

        <a-table
          :columns="moduleColumns"
          :data-source="visibleModuleRows"
          :pagination="false"
          row-key="key"
          size="middle"
          :scroll="{ x: 680 }"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'module'">
              <div class="module-name">
                <component
                  :is="record.icon"
                  :size="16"
                  :stroke-width="1.8"
                />
                <strong>{{ record.module }}</strong>
              </div>
            </template>
            <template v-else-if="column.key === 'status'">
              <a-tag
                :color="record.status === '已接入' ? 'success' : 'default'"
              >
                {{ record.status }}
              </a-tag>
            </template>
            <template v-else-if="column.key === 'action'">
              <a-button
                type="link"
                size="small"
                class="panel-link"
                @click="openModule(record.path)"
              >
                查看
              </a-button>
            </template>
          </template>
        </a-table>
      </section>

      <aside class="content-panel status-panel">
        <div class="panel-head">
          <div>
            <h2 class="section-title">基础设施</h2>
            <p class="section-caption">容器内实时连通检查</p>
          </div>
          <span
            class="status-mark"
            :class="{
              down: status?.status === 'DEGRADED',
              pending: !status,
            }"
          >
            <CircleCheck v-if="status?.status === 'UP'" :size="17" />
            <CircleAlert v-else :size="17" />
          </span>
        </div>

        <div v-if="statusError" class="status-error">
          <CircleAlert :size="15" />
          <span>{{ statusError }}</span>
        </div>

        <div class="component-list">
          <div
            v-for="component in componentRows"
            :key="component.key"
            class="component-row"
          >
            <span class="component-icon">
              <component :is="component.icon" :size="15" />
            </span>
            <span>{{ component.label }}</span>
            <span
              class="component-state"
              :class="{
                up: component.state === 'UP',
                down: component.state === 'DOWN',
              }"
            >
              {{ component.state }}
            </span>
          </div>
        </div>

        <div class="status-foot">
          <span>检查时间</span>
          <strong class="mono">{{ lastCheckedAt || '未完成' }}</strong>
        </div>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.dashboard {
  width: min(100%, 1480px);
  margin: 0 auto;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 22px;
  margin-bottom: 22px;
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.environment-label {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  color: var(--ink-500);
  font-size: 11px;
}

.environment-state {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #4c9b70;
}

.environment-state.degraded {
  background: var(--warning);
}

.summary-band {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  margin-bottom: 18px;
  border: 1px solid var(--line);
  border-radius: 7px;
  background: var(--surface);
}

.summary-cell {
  display: grid;
  min-width: 0;
  grid-template-columns: 34px 1fr auto;
  align-items: center;
  gap: 11px;
  padding: 17px 18px;
  border-right: 1px solid var(--line);
}

.summary-cell:last-child {
  border-right: 0;
}

.summary-icon {
  display: grid;
  width: 32px;
  height: 32px;
  place-items: center;
  border-radius: 5px;
  background: var(--brand-50);
  color: var(--brand-700);
}

.summary-cell > div:nth-child(2) {
  display: grid;
  min-width: 0;
  gap: 1px;
}

.summary-cell span {
  color: var(--ink-500);
  font-size: 10px;
}

.summary-cell strong {
  overflow: hidden;
  font-size: 13px;
  font-weight: 650;
  line-height: 1.35;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.summary-cell small {
  color: #8a948f;
  font-size: 9px;
  white-space: nowrap;
}

.dashboard-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 292px;
  gap: 18px;
}

.content-panel {
  min-width: 0;
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: 7px;
  background: var(--surface);
}

.panel-head {
  display: flex;
  min-height: 70px;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 15px 18px;
  border-bottom: 1px solid var(--line);
}

.panel-count {
  color: #9aa49f;
  font-size: 11px;
}

.module-name {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--ink-700);
}

.module-name strong {
  color: var(--ink-900);
  font-size: 12px;
  font-weight: 620;
}

.panel-link {
  padding-right: 0;
  padding-left: 0;
  font-size: 11px;
}

.status-panel {
  align-self: start;
}

.status-mark {
  display: grid;
  width: 30px;
  height: 30px;
  place-items: center;
  border-radius: 50%;
  background: var(--brand-50);
  color: var(--brand-700);
}

.status-mark.down {
  background: var(--warning-bg);
  color: var(--warning);
}

.status-mark.pending {
  background: #f3f5f4;
  color: #8e9993;
}

.status-error {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 13px 16px 0;
  padding: 9px 10px;
  border: 1px solid #efd9d9;
  border-radius: 5px;
  background: var(--danger-bg);
  color: var(--danger);
  font-size: 11px;
}

.component-list {
  display: grid;
  padding: 8px 16px 4px;
}

.component-row {
  display: grid;
  grid-template-columns: 28px 1fr auto;
  align-items: center;
  gap: 8px;
  min-height: 44px;
  border-bottom: 1px solid #edf0ee;
  color: var(--ink-700);
  font-size: 11px;
}

.component-row:last-child {
  border-bottom: 0;
}

.component-icon {
  display: grid;
  width: 25px;
  height: 25px;
  place-items: center;
  border-radius: 4px;
  background: #f5f7f6;
  color: #718079;
}

.component-state {
  color: #8a948f;
  font-family:
    'Cascadia Mono',
    Consolas,
    monospace;
  font-size: 9px;
  font-weight: 700;
}

.component-state.up {
  color: var(--brand-600);
}

.component-state.down {
  color: var(--danger);
}

.status-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px 14px;
  border-top: 1px solid var(--line);
  color: var(--ink-500);
  font-size: 10px;
}

.status-foot strong {
  color: var(--ink-700);
  font-size: 10px;
  font-weight: 500;
}

:deep(.ant-table-wrapper .ant-table) {
  font-size: 12px;
}

:deep(.ant-table-thead > tr > th) {
  padding-top: 11px;
  padding-bottom: 11px;
  font-size: 10px;
  font-weight: 650;
}

:deep(.ant-table-tbody > tr > td) {
  padding-top: 12px;
  padding-bottom: 12px;
}

@media (max-width: 1120px) {
  .summary-band {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .summary-cell:nth-child(2) {
    border-right: 0;
  }

  .summary-cell:nth-child(-n + 2) {
    border-bottom: 1px solid var(--line);
  }

  .dashboard-grid {
    grid-template-columns: 1fr;
  }

  .status-panel {
    width: 100%;
  }
}

@media (max-width: 700px) {
  .page-head {
    display: grid;
    gap: 14px;
  }

  .head-actions {
    justify-content: space-between;
  }

  .summary-band {
    grid-template-columns: 1fr;
  }

  .summary-cell {
    border-right: 0;
    border-bottom: 1px solid var(--line);
  }

  .summary-cell:last-child {
    border-bottom: 0;
  }
}
</style>
