<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import type { TablePaginationConfig } from 'ant-design-vue'
import {
  CheckCheck,
  ClipboardCheck,
  PackageCheck,
  Play,
  RefreshCw,
  Search,
  Truck,
} from '@lucide/vue'
import { ApiError } from '@/api/client'
import {
  fulfillmentApi,
  orderApi,
  type OrderSummary,
  type PickTask,
  type PickTaskStatus,
  type Shipment,
} from '@/api/business'
import { useSessionStore } from '@/stores/session'

type FulfillmentTab = 'picking' | 'shipping' | 'shipments'

const session = useSessionStore()
const activeTab = ref<FulfillmentTab>('picking')

const tasks = ref<PickTask[]>([])
const taskTotal = ref(0)
const taskPage = ref(1)
const taskPageSize = ref(20)
const taskKeyword = ref('')
const taskStatus = ref<string | undefined>('PENDING')
const tasksLoading = ref(false)
const taskError = ref('')

const readyOrders = ref<OrderSummary[]>([])
const readyTotal = ref(0)
const readyPage = ref(1)
const readyPageSize = ref(20)
const readyLoading = ref(false)
const readyError = ref('')

const shipments = ref<Shipment[]>([])
const shipmentTotal = ref(0)
const shipmentPage = ref(1)
const shipmentPageSize = ref(20)
const shipmentsLoading = ref(false)
const shipmentError = ref('')

const completeOpen = ref(false)
const completeTarget = ref<PickTask | null>(null)
const completeQty = ref(0)
const completing = ref(false)

const shipOpen = ref(false)
const shipTarget = ref<OrderSummary | null>(null)
const shipForm = reactive({
  carrier: '',
  trackingNo: '',
})
const shipping = ref(false)
const shipError = ref('')

const taskStatusOptions = [
  { label: '待拣货', value: 'PENDING' },
  { label: '拣货中', value: 'PICKING' },
  { label: '已拣货', value: 'PICKED' },
  { label: '已取消', value: 'CANCELLED' },
]

const taskColumns = [
  { title: '任务 / 订单', key: 'task', width: 220 },
  { title: 'SKU', key: 'sku', width: 240 },
  { title: '库位', key: 'location', width: 150 },
  { title: '应拣', dataIndex: 'expectedQty', key: 'expectedQty', width: 80, align: 'right' as const },
  { title: '已拣', dataIndex: 'pickedQty', key: 'pickedQty', width: 80, align: 'right' as const },
  { title: '状态', key: 'status', width: 100 },
  { title: '', key: 'action', width: 120, align: 'right' as const },
]

const readyColumns = [
  { title: '订单', key: 'order', width: 220 },
  { title: '渠道 / 外部单号', key: 'external', width: 200 },
  { title: '收件人', dataIndex: 'recipientName', key: 'recipientName', width: 120 },
  { title: '件数', dataIndex: 'totalQty', key: 'totalQty', width: 80, align: 'right' as const },
  { title: '创建时间', dataIndex: 'createdAt', key: 'createdAt', width: 160 },
  { title: '', key: 'action', width: 110, align: 'right' as const },
]

const shipmentColumns = [
  { title: '发货单号', key: 'shipment', width: 210 },
  { title: '订单号', key: 'order', width: 190 },
  { title: '承运商', dataIndex: 'carrier', key: 'carrier', width: 140 },
  { title: '物流单号', key: 'tracking', width: 200 },
  { title: '发货人', dataIndex: 'shippedBy', key: 'shippedBy', width: 120 },
  { title: '发货时间', dataIndex: 'shippedAt', key: 'shippedAt', width: 170 },
]

const taskPagination = computed<TablePaginationConfig>(() => ({
  current: taskPage.value,
  pageSize: taskPageSize.value,
  total: taskTotal.value,
  showSizeChanger: true,
  pageSizeOptions: ['10', '20', '50', '100'],
  showTotal: (count) => `共 ${count} 个任务`,
}))
const readyPagination = computed<TablePaginationConfig>(() => ({
  current: readyPage.value,
  pageSize: readyPageSize.value,
  total: readyTotal.value,
  showSizeChanger: true,
  pageSizeOptions: ['10', '20', '50'],
  showTotal: (count) => `共 ${count} 张待发货订单`,
}))
const shipmentPagination = computed<TablePaginationConfig>(() => ({
  current: shipmentPage.value,
  pageSize: shipmentPageSize.value,
  total: shipmentTotal.value,
  showSizeChanger: true,
  pageSizeOptions: ['10', '20', '50'],
  showTotal: (count) => `共 ${count} 条发货记录`,
}))

async function loadTasks(): Promise<void> {
  tasksLoading.value = true
  taskError.value = ''
  try {
    const result = await fulfillmentApi.pickTasks({
      keyword: taskKeyword.value.trim(),
      status: taskStatus.value,
      page: taskPage.value,
      pageSize: taskPageSize.value,
    })
    tasks.value = result.items
    taskTotal.value = result.total
  } catch (error) {
    taskError.value = messageOf(error)
  } finally {
    tasksLoading.value = false
  }
}

async function loadReadyOrders(): Promise<void> {
  readyLoading.value = true
  readyError.value = ''
  try {
    const result = await orderApi.list({
      status: 'PICKED',
      page: readyPage.value,
      pageSize: readyPageSize.value,
    })
    readyOrders.value = result.items
    readyTotal.value = result.total
  } catch (error) {
    readyError.value = messageOf(error)
  } finally {
    readyLoading.value = false
  }
}

async function loadShipments(): Promise<void> {
  shipmentsLoading.value = true
  shipmentError.value = ''
  try {
    const result = await fulfillmentApi.shipments({
      page: shipmentPage.value,
      pageSize: shipmentPageSize.value,
    })
    shipments.value = result.items
    shipmentTotal.value = result.total
  } catch (error) {
    shipmentError.value = messageOf(error)
  } finally {
    shipmentsLoading.value = false
  }
}

function changeTab(key: string | number): void {
  activeTab.value = String(key) as FulfillmentTab
  if (activeTab.value === 'picking') void loadTasks()
  if (activeTab.value === 'shipping') void loadReadyOrders()
  if (activeTab.value === 'shipments') void loadShipments()
}

function searchTasks(): void {
  taskPage.value = 1
  void loadTasks()
}

function resetTaskFilters(): void {
  taskKeyword.value = ''
  taskStatus.value = 'PENDING'
  taskPage.value = 1
  void loadTasks()
}

function handleTaskTableChange(next: TablePaginationConfig): void {
  taskPage.value = next.current || 1
  taskPageSize.value = next.pageSize || 20
  void loadTasks()
}

function handleReadyTableChange(next: TablePaginationConfig): void {
  readyPage.value = next.current || 1
  readyPageSize.value = next.pageSize || 20
  void loadReadyOrders()
}

function handleShipmentTableChange(next: TablePaginationConfig): void {
  shipmentPage.value = next.current || 1
  shipmentPageSize.value = next.pageSize || 20
  void loadShipments()
}

async function startTask(task: PickTask): Promise<void> {
  try {
    await fulfillmentApi.startTask(task.id)
    message.success(`任务 ${task.taskNo} 已开始`)
    await Promise.all([loadTasks(), loadReadyOrders()])
  } catch (error) {
    message.error(messageOf(error))
  }
}

function openComplete(task: PickTask): void {
  completeTarget.value = task
  completeQty.value = task.expectedQty
  completeOpen.value = true
}

async function completeTask(): Promise<void> {
  if (!completeTarget.value) return
  if (completeQty.value !== completeTarget.value.expectedQty) {
    message.warning('首版要求实际拣货数量等于应拣数量')
    return
  }
  completing.value = true
  try {
    await fulfillmentApi.completeTask(
      completeTarget.value.id,
      completeQty.value,
    )
    completeOpen.value = false
    message.success('拣货任务已完成')
    await Promise.all([
      loadTasks(),
      loadReadyOrders(),
      loadShipments(),
    ])
  } catch (error) {
    message.error(messageOf(error))
  } finally {
    completing.value = false
  }
}

function openShip(order: OrderSummary): void {
  shipTarget.value = order
  shipForm.carrier = ''
  shipForm.trackingNo = ''
  shipError.value = ''
  shipOpen.value = true
}

async function shipOrder(): Promise<void> {
  if (!shipTarget.value) return
  if (!shipForm.carrier.trim() || !shipForm.trackingNo.trim()) {
    shipError.value = '请填写物流承运商和物流单号'
    return
  }
  shipping.value = true
  shipError.value = ''
  try {
    await fulfillmentApi.ship(shipTarget.value.id, {
      carrier: shipForm.carrier.trim(),
      trackingNo: shipForm.trackingNo.trim(),
    })
    shipOpen.value = false
    message.success('订单已发货并扣减库存')
    await Promise.all([loadReadyOrders(), loadShipments()])
  } catch (error) {
    shipError.value = messageOf(error)
  } finally {
    shipping.value = false
  }
}

function taskStatusMeta(
  status: PickTaskStatus,
): { text: string; color: string } {
  const map: Record<PickTaskStatus, { text: string; color: string }> = {
    PENDING: { text: '待拣货', color: 'default' },
    PICKING: { text: '拣货中', color: 'processing' },
    PICKED: { text: '已拣货', color: 'success' },
    CANCELLED: { text: '已取消', color: 'default' },
  }
  return map[status]
}

function messageOf(error: unknown): string {
  if (error instanceof ApiError) return error.message
  return '请求失败，请检查服务状态'
}

onMounted(async () => {
  try {
    await Promise.all([loadTasks(), loadReadyOrders(), loadShipments()])
  } catch (error) {
    taskError.value = messageOf(error)
  }
})
</script>

<template>
  <div class="business-page">
    <header class="business-page-head">
      <div>
        <div class="business-page-kicker">
          <PackageCheck :size="14" />
          Fulfillment
        </div>
        <h1 class="page-title">履约管理</h1>
        <p class="page-subtitle">
          按库位执行拣货与复核，全部任务完成后录入物流信息并完成出库。
        </p>
      </div>
    </header>

    <section class="business-surface">
      <a-tabs
        :active-key="activeTab"
        class="fulfillment-tabs"
        @change="changeTab"
      >
        <a-tab-pane key="picking" tab="拣货任务" />
        <a-tab-pane
          v-if="session.hasPermission('fulfillment:ship')"
          key="shipping"
          tab="待发货"
        />
        <a-tab-pane
          v-if="session.hasPermission('fulfillment:ship')"
          key="shipments"
          tab="发货记录"
        />
      </a-tabs>

      <template v-if="activeTab === 'picking'">
        <a-alert
          v-if="taskError"
          class="business-alert fulfillment-alert"
          type="error"
          show-icon
          closable
          :message="taskError"
          @close="taskError = ''"
        />
        <div class="business-toolbar">
          <div class="business-filters">
            <a-input
              v-model:value="taskKeyword"
              allow-clear
              placeholder="搜索任务号、订单号、SKU"
              @press-enter="searchTasks"
            >
              <template #prefix><Search :size="15" /></template>
            </a-input>
            <a-select
              v-model:value="taskStatus"
              allow-clear
              class="business-filter-select"
              placeholder="全部状态"
              :options="taskStatusOptions"
            />
            <a-button @click="searchTasks">查询</a-button>
            <a-button @click="resetTaskFilters">重置</a-button>
          </div>
          <a-tooltip title="刷新拣货任务">
            <a-button :loading="tasksLoading" @click="loadTasks">
              <template #icon><RefreshCw :size="15" /></template>
            </a-button>
          </a-tooltip>
        </div>

        <a-table
          :columns="taskColumns"
          :data-source="tasks"
          :loading="tasksLoading"
          :pagination="taskPagination"
          :scroll="{ x: 980 }"
          row-key="id"
          size="middle"
          @change="handleTaskTableChange"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'task'">
              <div class="cell-stack">
                <strong class="mono">{{ record.taskNo }}</strong>
                <span class="mono">{{ record.orderNo }}</span>
              </div>
            </template>
            <template v-else-if="column.key === 'sku'">
              <div class="cell-stack">
                <strong>{{ record.skuCode }} · {{ record.skuName }}</strong>
              </div>
            </template>
            <template v-else-if="column.key === 'location'">
              <div class="cell-stack">
                <strong class="mono">{{ record.locationCode }}</strong>
                <span>{{ record.warehouseName }}</span>
              </div>
            </template>
            <template v-else-if="column.key === 'status'">
              <a-tag :color="taskStatusMeta(record.status).color">
                {{ taskStatusMeta(record.status).text }}
              </a-tag>
            </template>
            <template v-else-if="column.key === 'action'">
              <div class="table-actions">
                <a-button
                  v-if="record.status === 'PENDING'"
                  type="link"
                  size="small"
                  @click="startTask(record)"
                >
                  <Play :size="12" />
                  开始
                </a-button>
                <a-button
                  v-if="record.status === 'PICKING'"
                  type="link"
                  size="small"
                  @click="openComplete(record)"
                >
                  <CheckCheck :size="12" />
                  完成
                </a-button>
              </div>
            </template>
          </template>
        </a-table>
      </template>

      <template v-else-if="activeTab === 'shipping'">
        <a-alert
          v-if="readyError"
          class="business-alert fulfillment-alert"
          type="error"
          show-icon
          closable
          :message="readyError"
          @close="readyError = ''"
        />
        <div class="business-toolbar">
          <span class="toolbar-note">
            拣货全部完成的订单进入待发货，重复提交相同物流信息不会重复扣库存。
          </span>
          <a-tooltip title="刷新待发货订单">
            <a-button :loading="readyLoading" @click="loadReadyOrders">
              <template #icon><RefreshCw :size="15" /></template>
            </a-button>
          </a-tooltip>
        </div>

        <a-table
          :columns="readyColumns"
          :data-source="readyOrders"
          :loading="readyLoading"
          :pagination="readyPagination"
          :scroll="{ x: 900 }"
          row-key="id"
          size="middle"
          @change="handleReadyTableChange"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'order'">
              <div class="cell-stack">
                <strong class="mono">{{ record.orderNo }}</strong>
                <span>{{ record.recipientName }}</span>
              </div>
            </template>
            <template v-else-if="column.key === 'external'">
              <div class="cell-stack">
                <strong class="mono">{{ record.externalOrderNo }}</strong>
                <span>{{ record.channelCode }}</span>
              </div>
            </template>
            <template v-else-if="column.key === 'action'">
              <a-button type="link" size="small" @click="openShip(record)">
                <Truck :size="12" />
                发货
              </a-button>
            </template>
          </template>
        </a-table>
      </template>

      <template v-else>
        <a-alert
          v-if="shipmentError"
          class="business-alert fulfillment-alert"
          type="error"
          show-icon
          closable
          :message="shipmentError"
          @close="shipmentError = ''"
        />
        <div class="business-toolbar">
          <span class="toolbar-note">每张订单只允许一条成功发货记录。</span>
          <a-tooltip title="刷新发货记录">
            <a-button :loading="shipmentsLoading" @click="loadShipments">
              <template #icon><RefreshCw :size="15" /></template>
            </a-button>
          </a-tooltip>
        </div>

        <a-table
          :columns="shipmentColumns"
          :data-source="shipments"
          :loading="shipmentsLoading"
          :pagination="shipmentPagination"
          :scroll="{ x: 980 }"
          row-key="id"
          size="middle"
          @change="handleShipmentTableChange"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'shipment'">
              <div class="cell-stack">
                <strong class="mono">{{ record.shipmentNo }}</strong>
                <span>已完成出库</span>
              </div>
            </template>
            <template v-else-if="column.key === 'order'">
              <span class="mono">{{ record.orderNo }}</span>
            </template>
            <template v-else-if="column.key === 'tracking'">
              <span class="mono">{{ record.trackingNo }}</span>
            </template>
          </template>
        </a-table>
      </template>
    </section>

    <a-drawer
      v-model:open="completeOpen"
      title="完成拣货与复核"
      width="min(420px, 100vw)"
    >
      <div v-if="completeTarget" class="complete-card">
        <div>
          <span>任务号</span>
          <strong class="mono">{{ completeTarget.taskNo }}</strong>
        </div>
        <div>
          <span>SKU</span>
          <strong>{{ completeTarget.skuCode }} · {{ completeTarget.skuName }}</strong>
        </div>
        <div>
          <span>库位</span>
          <strong class="mono">
            {{ completeTarget.warehouseName }} / {{ completeTarget.locationCode }}
          </strong>
        </div>
      </div>
      <a-form layout="vertical">
        <a-form-item label="实际拣货数量" required>
          <a-input-number
            v-model:value="completeQty"
            :min="1"
            :max="completeTarget?.expectedQty"
            :precision="0"
            style="width: 100%"
          />
        </a-form-item>
      </a-form>
      <div class="business-drawer-actions">
        <a-button @click="completeOpen = false">取消</a-button>
        <a-button type="primary" :loading="completing" @click="completeTask">
          <ClipboardCheck :size="15" />
          确认复核
        </a-button>
      </div>
    </a-drawer>

    <a-drawer
      v-model:open="shipOpen"
      title="订单发货"
      width="min(430px, 100vw)"
      destroy-on-close
    >
      <a-alert
        v-if="shipError"
        class="business-alert"
        type="error"
        show-icon
        :message="shipError"
      />
      <div class="ship-order">
        <span>确认发货</span>
        <strong class="mono">{{ shipTarget?.orderNo }}</strong>
        <small>{{ shipTarget?.recipientName }} · {{ shipTarget?.channelCode }}</small>
      </div>
      <a-form layout="vertical">
        <a-form-item label="物流承运商" required>
          <a-input
            v-model:value="shipForm.carrier"
            placeholder="例如 顺丰速运 / 中通快递"
            :maxlength="100"
          />
        </a-form-item>
        <a-form-item label="物流单号" required>
          <a-input
            v-model:value="shipForm.trackingNo"
            class="mono"
            :maxlength="100"
          />
        </a-form-item>
      </a-form>
      <div class="business-drawer-actions">
        <a-button @click="shipOpen = false">取消</a-button>
        <a-button type="primary" :loading="shipping" @click="shipOrder">
          <Truck :size="15" />
          确认发货
        </a-button>
      </div>
    </a-drawer>
  </div>
</template>

<style scoped>
.fulfillment-tabs {
  padding: 0 16px;
}

.fulfillment-alert {
  margin: 14px 16px 0;
}

.toolbar-note {
  color: var(--ink-500);
  font-size: 11px;
}

.complete-card,
.ship-order {
  display: grid;
  gap: 8px;
  margin-bottom: 18px;
  padding: 13px 14px;
  border: 1px solid var(--line);
  border-radius: 6px;
  background: #f8faf9;
}

.complete-card > div {
  display: grid;
  grid-template-columns: 90px 1fr;
  gap: 10px;
}

.complete-card span,
.ship-order span {
  color: var(--ink-500);
  font-size: 10px;
}

.complete-card strong,
.ship-order strong {
  font-size: 12px;
}

.ship-order small {
  color: var(--ink-500);
  font-size: 10px;
}
</style>
