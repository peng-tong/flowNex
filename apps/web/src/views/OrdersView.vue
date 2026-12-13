<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message, Modal } from 'ant-design-vue'
import type { TablePaginationConfig } from 'ant-design-vue'
import {
  ClipboardList,
  FileCheck2,
  PackageSearch,
  Plus,
  RefreshCw,
  Search,
  Send,
  Sparkles,
  Trash2,
  Upload,
} from '@lucide/vue'
import { ApiError } from '@/api/client'
import {
  masterDataApi,
  orderApi,
  orderImportApi,
  type ImportBatch,
  type ImportBatchDetail,
  type ImportBatchStatus,
  type MasterDataOptions,
  type OrderDetail,
  type OrderStatus,
  type OrderSummary,
} from '@/api/business'
import { useSessionStore } from '@/stores/session'

type OrdersTab = 'orders' | 'imports'
type CreateMode = 'manual' | 'simulate'

interface OrderLineDraft {
  skuId?: string
  orderedQty: number
  unitPrice: number
}

const session = useSessionStore()
const activeTab = ref<OrdersTab>('orders')
const orders = ref<OrderSummary[]>([])
const orderTotal = ref(0)
const orderPage = ref(1)
const orderPageSize = ref(20)
const keyword = ref('')
const statusFilter = ref<string | undefined>()
const ordersLoading = ref(false)
const pageError = ref('')
const options = ref<MasterDataOptions>({
  warehouses: [],
  locations: [],
  skus: [],
  suppliers: [],
})

const imports = ref<ImportBatch[]>([])
const importTotal = ref(0)
const importPage = ref(1)
const importPageSize = ref(20)
const importStatus = ref<string | undefined>()
const importsLoading = ref(false)
const importError = ref('')
const uploading = ref(false)
const importDetailOpen = ref(false)
const importDetail = ref<ImportBatchDetail | null>(null)
const importDetailLoading = ref(false)

const createOpen = ref(false)
const createMode = ref<CreateMode>('manual')
const createError = ref('')
const creating = ref(false)
const createForm = reactive({
  channelCode: 'MANUAL',
  externalOrderNo: '',
  recipientName: '',
  recipientPhone: '',
  shippingAddress: '',
  remark: '',
  lines: [newLine()] as OrderLineDraft[],
})

const detailOpen = ref(false)
const detailLoading = ref(false)
const detail = ref<OrderDetail | null>(null)

const orderStatusOptions = [
  { label: '待分配', value: 'PENDING_ALLOCATION' },
  { label: '已分配', value: 'ALLOCATED' },
  { label: '拣货中', value: 'PICKING' },
  { label: '已拣货', value: 'PICKED' },
  { label: '已发货', value: 'SHIPPED' },
  { label: '已取消', value: 'CANCELLED' },
]

const importStatusOptions = [
  { label: '排队中', value: 'PENDING' },
  { label: '处理中', value: 'PROCESSING' },
  { label: '全部成功', value: 'SUCCEEDED' },
  { label: '部分失败', value: 'PARTIAL_FAILED' },
  { label: '处理失败', value: 'FAILED' },
]

const orderColumns = [
  { title: '订单', key: 'order', width: 220 },
  { title: '渠道单号', key: 'external', width: 190 },
  { title: '收件人', dataIndex: 'recipientName', key: 'recipientName', width: 120 },
  { title: '商品/数量', key: 'quantity', width: 120 },
  { title: '金额', key: 'amount', width: 120, align: 'right' as const },
  { title: '状态', key: 'status', width: 105 },
  { title: '创建时间', dataIndex: 'createdAt', key: 'createdAt', width: 160 },
  { title: '', key: 'action', width: 150, align: 'right' as const },
]

const importColumns = [
  { title: '文件', key: 'file', width: 260 },
  { title: '状态', key: 'status', width: 110 },
  { title: '总行数', dataIndex: 'totalRows', key: 'totalRows', width: 90, align: 'right' as const },
  { title: '成功', dataIndex: 'successRows', key: 'successRows', width: 80, align: 'right' as const },
  { title: '失败', dataIndex: 'failedRows', key: 'failedRows', width: 80, align: 'right' as const },
  { title: '错误摘要', key: 'summary' },
  { title: '创建时间', dataIndex: 'createdAt', key: 'createdAt', width: 160 },
  { title: '', key: 'action', width: 74, align: 'right' as const },
]

const orderPagination = computed<TablePaginationConfig>(() => ({
  current: orderPage.value,
  pageSize: orderPageSize.value,
  total: orderTotal.value,
  showSizeChanger: true,
  pageSizeOptions: ['10', '20', '50', '100'],
  showTotal: (count) => `共 ${count} 张订单`,
}))
const importPagination = computed<TablePaginationConfig>(() => ({
  current: importPage.value,
  pageSize: importPageSize.value,
  total: importTotal.value,
  showSizeChanger: true,
  pageSizeOptions: ['10', '20', '50'],
  showTotal: (count) => `共 ${count} 个批次`,
}))
const skuOptions = computed(() =>
  options.value.skus.map((sku) => ({
    label: `${sku.code} · ${sku.name}${sku.detail ? ` / ${sku.detail}` : ''}`,
    value: sku.id,
  })),
)
const createAmount = computed(() =>
  createForm.lines.reduce(
    (sum, line) => sum + (line.orderedQty || 0) * (line.unitPrice || 0),
    0,
  ),
)

function newLine(): OrderLineDraft {
  return {
    skuId: undefined,
    orderedQty: 1,
    unitPrice: 0,
  }
}

async function loadOptions(): Promise<void> {
  options.value = await masterDataApi.options()
}

async function loadOrders(): Promise<void> {
  ordersLoading.value = true
  pageError.value = ''
  try {
    const result = await orderApi.list({
      keyword: keyword.value.trim(),
      status: statusFilter.value,
      page: orderPage.value,
      pageSize: orderPageSize.value,
    })
    orders.value = result.items
    orderTotal.value = result.total
  } catch (error) {
    pageError.value = messageOf(error)
  } finally {
    ordersLoading.value = false
  }
}

async function loadImports(): Promise<void> {
  importsLoading.value = true
  importError.value = ''
  try {
    const result = await orderImportApi.list({
      status: importStatus.value,
      page: importPage.value,
      pageSize: importPageSize.value,
    })
    imports.value = result.items
    importTotal.value = result.total
  } catch (error) {
    importError.value = messageOf(error)
  } finally {
    importsLoading.value = false
  }
}

function changeTab(key: string | number): void {
  activeTab.value = String(key) as OrdersTab
  pageError.value = ''
  importError.value = ''
  if (activeTab.value === 'orders') {
    void loadOrders()
  } else {
    void loadImports()
  }
}

function searchOrders(): void {
  orderPage.value = 1
  void loadOrders()
}

function resetOrderFilters(): void {
  keyword.value = ''
  statusFilter.value = undefined
  orderPage.value = 1
  void loadOrders()
}

function handleOrderTableChange(next: TablePaginationConfig): void {
  orderPage.value = next.current || 1
  orderPageSize.value = next.pageSize || 20
  void loadOrders()
}

function searchImports(): void {
  importPage.value = 1
  void loadImports()
}

function handleImportTableChange(next: TablePaginationConfig): void {
  importPage.value = next.current || 1
  importPageSize.value = next.pageSize || 20
  void loadImports()
}

function openCreate(mode: CreateMode): void {
  createMode.value = mode
  createError.value = ''
  createForm.channelCode = mode === 'manual' ? 'MANUAL' : 'SIMULATION'
  createForm.externalOrderNo = ''
  createForm.recipientName = ''
  createForm.recipientPhone = ''
  createForm.shippingAddress = ''
  createForm.remark = ''
  createForm.lines = [newLine()]
  createOpen.value = true
}

function addLine(): void {
  createForm.lines.push(newLine())
}

function removeLine(index: number): void {
  if (createForm.lines.length === 1) return
  createForm.lines.splice(index, 1)
}

async function createOrder(): Promise<void> {
  createError.value = ''
  if (
    createMode.value === 'manual' &&
    (!createForm.channelCode.trim() || !createForm.externalOrderNo.trim())
  ) {
    createError.value = '请填写渠道标识和外部订单号'
    return
  }
  if (
    !createForm.recipientName.trim() ||
    !createForm.recipientPhone.trim() ||
    !createForm.shippingAddress.trim()
  ) {
    createError.value = '请完整填写收件信息'
    return
  }
  if (
    createForm.lines.some(
      (line) => !line.skuId || !line.orderedQty || line.unitPrice == null,
    )
  ) {
    createError.value = '请完整填写订单明细'
    return
  }
  const skuIds = createForm.lines.map((line) => line.skuId)
  if (new Set(skuIds).size !== skuIds.length) {
    createError.value = '同一 SKU 只能出现一次'
    return
  }

  const payload = {
    recipientName: createForm.recipientName.trim(),
    recipientPhone: createForm.recipientPhone.trim(),
    shippingAddress: createForm.shippingAddress.trim(),
    remark: createForm.remark.trim() || undefined,
    lines: createForm.lines.map((line) => ({
      skuId: line.skuId!,
      orderedQty: line.orderedQty,
      unitPrice: line.unitPrice,
    })),
  }

  creating.value = true
  try {
    const created =
      createMode.value === 'manual'
        ? await orderApi.create({
            ...payload,
            channelCode: createForm.channelCode.trim(),
            externalOrderNo: createForm.externalOrderNo.trim(),
          })
        : await orderApi.simulate(payload)
    createOpen.value = false
    message.success('订单已创建')
    await loadOrders()
    await openDetail(created.id)
  } catch (error) {
    createError.value = messageOf(error)
  } finally {
    creating.value = false
  }
}

async function openDetail(id: string): Promise<void> {
  detailOpen.value = true
  detailLoading.value = true
  try {
    detail.value = await orderApi.detail(id)
  } catch (error) {
    message.error(messageOf(error))
    detailOpen.value = false
  } finally {
    detailLoading.value = false
  }
}

function runOrderAction(
  row: OrderSummary,
  action: 'allocate' | 'cancel',
): void {
  const isAllocate = action === 'allocate'
  Modal.confirm({
    title: isAllocate ? '分配库存' : '取消订单',
    content: isAllocate
      ? `确认按库位可用库存为 ${row.orderNo} 分配库存？`
      : `确认取消 ${row.orderNo} 并释放已占用库存？`,
    okText: '确认',
    cancelText: '返回',
    async onOk() {
      try {
        if (isAllocate) await orderApi.allocate(row.id)
        else await orderApi.cancel(row.id)
        message.success(isAllocate ? '库存分配成功' : '订单已取消')
        detail.value = await orderApi.detail(row.id)
        await loadOrders()
      } catch (error) {
        message.error(messageOf(error))
        throw error
      }
    },
  })
}

async function uploadCsv(file: File): Promise<boolean> {
  uploading.value = true
  try {
    const batch = await orderImportApi.upload(file)
    message.success(`CSV 已进入处理队列：${batch.fileName}`)
    activeTab.value = 'imports'
    importPage.value = 1
    await loadImports()
    window.setTimeout(() => void loadImports(), 2500)
  } catch (error) {
    message.error(messageOf(error))
  } finally {
    uploading.value = false
  }
  return false
}

async function openImportDetail(id: string): Promise<void> {
  importDetailOpen.value = true
  importDetailLoading.value = true
  try {
    importDetail.value = await orderImportApi.detail(id)
  } catch (error) {
    message.error(messageOf(error))
    importDetailOpen.value = false
  } finally {
    importDetailLoading.value = false
  }
}

function orderStatusMeta(status: OrderStatus): { text: string; color: string } {
  const map: Record<OrderStatus, { text: string; color: string }> = {
    PENDING_ALLOCATION: { text: '待分配', color: 'default' },
    ALLOCATED: { text: '已分配', color: 'cyan' },
    PICKING: { text: '拣货中', color: 'processing' },
    PICKED: { text: '已拣货', color: 'orange' },
    SHIPPED: { text: '已发货', color: 'success' },
    CANCELLED: { text: '已取消', color: 'default' },
  }
  return map[status]
}

function importStatusMeta(
  status: ImportBatchStatus,
): { text: string; color: string } {
  const map: Record<ImportBatchStatus, { text: string; color: string }> = {
    PENDING: { text: '排队中', color: 'default' },
    PROCESSING: { text: '处理中', color: 'processing' },
    SUCCEEDED: { text: '全部成功', color: 'success' },
    PARTIAL_FAILED: { text: '部分失败', color: 'warning' },
    FAILED: { text: '处理失败', color: 'error' },
  }
  return map[status]
}

function sourceText(source: string): string {
  return { MANUAL: '手工建单', CSV: 'CSV 导入', CHANNEL: '模拟渠道' }[source] || source
}

function money(value: number): string {
  return `¥${Number(value || 0).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })}`
}

function messageOf(error: unknown): string {
  if (error instanceof ApiError) return error.message
  return '请求失败，请检查服务状态'
}

onMounted(async () => {
  try {
    await Promise.all([loadOptions(), loadOrders()])
  } catch (error) {
    pageError.value = messageOf(error)
  }
})
</script>

<template>
  <div class="business-page">
    <header class="business-page-head">
      <div>
        <div class="business-page-kicker">
          <ClipboardList :size="14" />
          Order Management
        </div>
        <h1 class="page-title">订单管理</h1>
        <p class="page-subtitle">
          手工建单、模拟渠道和 CSV 批量导入共用同一套去重、库存分配与履约状态。
        </p>
      </div>
      <div class="business-actions">
        <a-button
          v-if="session.hasPermission('order:create')"
          @click="openCreate('simulate')"
        >
          <template #icon><Sparkles :size="16" /></template>
          模拟订单
        </a-button>
        <a-button
          v-if="session.hasPermission('order:create')"
          type="primary"
          @click="openCreate('manual')"
        >
          <template #icon><Plus :size="16" /></template>
          手工建单
        </a-button>
      </div>
    </header>

    <section class="business-surface">
      <a-tabs :active-key="activeTab" class="order-tabs" @change="changeTab">
        <a-tab-pane key="orders" tab="销售订单" />
        <a-tab-pane key="imports" tab="导入批次" />
      </a-tabs>

      <template v-if="activeTab === 'orders'">
        <a-alert
          v-if="pageError"
          class="business-alert order-alert"
          type="error"
          show-icon
          closable
          :message="pageError"
          @close="pageError = ''"
        />
        <div class="business-toolbar">
          <div class="business-filters">
            <a-input
              v-model:value="keyword"
              allow-clear
              placeholder="搜索订单号、外部单号、收件人"
              @press-enter="searchOrders"
            >
              <template #prefix><Search :size="15" /></template>
            </a-input>
            <a-select
              v-model:value="statusFilter"
              allow-clear
              class="business-filter-select"
              placeholder="全部状态"
              :options="orderStatusOptions"
            />
            <a-button @click="searchOrders">查询</a-button>
            <a-button @click="resetOrderFilters">重置</a-button>
          </div>
          <a-tooltip title="刷新订单">
            <a-button :loading="ordersLoading" @click="loadOrders">
              <template #icon><RefreshCw :size="15" /></template>
            </a-button>
          </a-tooltip>
        </div>

        <a-table
          :columns="orderColumns"
          :data-source="orders"
          :loading="ordersLoading"
          :pagination="orderPagination"
          :scroll="{ x: 1150 }"
          row-key="id"
          size="middle"
          @change="handleOrderTableChange"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'order'">
              <div class="cell-stack">
                <strong class="mono">{{ record.orderNo }}</strong>
                <span>{{ sourceText(record.sourceType) }}</span>
              </div>
            </template>
            <template v-else-if="column.key === 'external'">
              <div class="cell-stack">
                <strong class="mono">{{ record.externalOrderNo }}</strong>
                <span>{{ record.channelCode }}</span>
              </div>
            </template>
            <template v-else-if="column.key === 'quantity'">
              <span>{{ record.lineCount }} 项 / {{ record.totalQty }} 件</span>
            </template>
            <template v-else-if="column.key === 'amount'">
              <span class="mono">{{ money(record.totalAmount) }}</span>
            </template>
            <template v-else-if="column.key === 'status'">
              <a-tag :color="orderStatusMeta(record.status).color">
                {{ orderStatusMeta(record.status).text }}
              </a-tag>
            </template>
            <template v-else-if="column.key === 'action'">
              <div class="table-actions">
                <a-button type="link" size="small" @click="openDetail(record.id)">
                  详情
                </a-button>
                <a-button
                  v-if="record.status === 'PENDING_ALLOCATION' && session.hasPermission('order:allocate')"
                  type="link"
                  size="small"
                  @click="runOrderAction(record, 'allocate')"
                >
                  分配
                </a-button>
                <a-button
                  v-if="['PENDING_ALLOCATION', 'ALLOCATED'].includes(record.status) && session.hasPermission('order:cancel')"
                  type="link"
                  size="small"
                  danger
                  @click="runOrderAction(record, 'cancel')"
                >
                  取消
                </a-button>
              </div>
            </template>
          </template>
        </a-table>
      </template>

      <template v-else>
        <a-alert
          v-if="importError"
          class="business-alert order-alert"
          type="error"
          show-icon
          closable
          :message="importError"
          @close="importError = ''"
        />
        <div class="business-toolbar">
          <div class="business-filters">
            <a-select
              v-model:value="importStatus"
              allow-clear
              class="business-filter-select"
              placeholder="全部状态"
              :options="importStatusOptions"
            />
            <a-button @click="searchImports">查询</a-button>
            <a-upload
              v-if="session.hasPermission('order:create')"
              accept=".csv,text/csv"
              :show-upload-list="false"
              :before-upload="uploadCsv"
            >
              <a-button type="primary" :loading="uploading">
                <template #icon><Upload :size="15" /></template>
                导入 CSV
              </a-button>
            </a-upload>
          </div>
          <a-tooltip title="刷新导入批次">
            <a-button :loading="importsLoading" @click="loadImports">
              <template #icon><RefreshCw :size="15" /></template>
            </a-button>
          </a-tooltip>
        </div>

        <div class="csv-hint">
          <FileCheck2 :size="15" />
          <span>
            必填列：channel_code、external_order_no、recipient_name、recipient_phone、shipping_address、sku_code、ordered_qty、unit_price；备注列 remark 可选。
          </span>
        </div>

        <a-table
          :columns="importColumns"
          :data-source="imports"
          :loading="importsLoading"
          :pagination="importPagination"
          :scroll="{ x: 1050 }"
          row-key="id"
          size="middle"
          @change="handleImportTableChange"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'file'">
              <div class="file-cell">
                <FileCheck2 :size="16" />
                <div class="cell-stack">
                  <strong>{{ record.fileName }}</strong>
                  <span class="mono">BATCH {{ record.id }}</span>
                </div>
              </div>
            </template>
            <template v-else-if="column.key === 'status'">
              <a-tag :color="importStatusMeta(record.status).color">
                {{ importStatusMeta(record.status).text }}
              </a-tag>
            </template>
            <template v-else-if="column.key === 'successRows'">
              <span class="mono success-count">{{ record.successRows }}</span>
            </template>
            <template v-else-if="column.key === 'failedRows'">
              <span class="mono" :class="{ 'error-count': record.failedRows > 0 }">
                {{ record.failedRows }}
              </span>
            </template>
            <template v-else-if="column.key === 'summary'">
              <span class="summary-cell">
                {{ record.errorSummary || '无错误' }}
              </span>
            </template>
            <template v-else-if="column.key === 'action'">
              <a-button
                type="link"
                size="small"
                @click="openImportDetail(record.id)"
              >
                查看
              </a-button>
            </template>
          </template>
        </a-table>
      </template>
    </section>

    <a-drawer
      v-model:open="createOpen"
      :title="createMode === 'manual' ? '手工创建订单' : '生成模拟渠道订单'"
      width="min(760px, 100vw)"
      destroy-on-close
    >
      <a-alert
        v-if="createError"
        class="business-alert"
        type="error"
        show-icon
        :message="createError"
      />

      <a-form layout="vertical">
        <div v-if="createMode === 'manual'" class="form-grid">
          <a-form-item label="渠道标识" required>
            <a-input v-model:value="createForm.channelCode" placeholder="例如 TAOBAO" />
          </a-form-item>
          <a-form-item label="外部订单号" required>
            <a-input v-model:value="createForm.externalOrderNo" class="mono" />
          </a-form-item>
        </div>

        <div class="form-grid">
          <a-form-item label="收件人" required>
            <a-input v-model:value="createForm.recipientName" />
          </a-form-item>
          <a-form-item label="联系电话" required>
            <a-input v-model:value="createForm.recipientPhone" />
          </a-form-item>
        </div>
        <a-form-item label="收货地址" required>
          <a-textarea
            v-model:value="createForm.shippingAddress"
            :rows="2"
            :maxlength="500"
          />
        </a-form-item>
        <a-form-item label="订单备注">
          <a-input v-model:value="createForm.remark" :maxlength="500" />
        </a-form-item>

        <div class="drawer-section">
          <div class="section-row">
            <div>
              <h3 class="section-title">订单明细</h3>
              <p class="section-caption">同一 SKU 只能出现一次</p>
            </div>
            <a-button size="small" @click="addLine">
              <template #icon><Plus :size="14" /></template>
              添加明细
            </a-button>
          </div>

          <div
            v-for="(line, index) in createForm.lines"
            :key="index"
            class="line-editor"
          >
            <a-form-item label="SKU">
              <a-select
                v-model:value="line.skuId"
                show-search
                option-filter-prop="label"
                :options="skuOptions"
                placeholder="选择 SKU"
              />
            </a-form-item>
            <a-form-item label="数量">
              <a-input-number
                v-model:value="line.orderedQty"
                :min="1"
                :precision="0"
                style="width: 100%"
              />
            </a-form-item>
            <a-form-item label="单价">
              <a-input-number
                v-model:value="line.unitPrice"
                :min="0"
                :precision="2"
                style="width: 100%"
              />
            </a-form-item>
            <a-button
              type="text"
              danger
              :disabled="createForm.lines.length === 1"
              @click="removeLine(index)"
            >
              <Trash2 :size="15" />
            </a-button>
          </div>
          <div class="summary-inline">
            <span>订单金额 <strong>{{ money(createAmount) }}</strong></span>
            <span>
              可在创建后进入详情执行库存分配
            </span>
          </div>
        </div>
      </a-form>

      <div class="business-drawer-actions">
        <a-button @click="createOpen = false">取消</a-button>
        <a-button type="primary" :loading="creating" @click="createOrder">
          <Send :size="15" />
          {{ createMode === 'manual' ? '创建订单' : '生成订单' }}
        </a-button>
      </div>
    </a-drawer>

    <a-drawer
      v-model:open="detailOpen"
      title="订单详情"
      width="min(760px, 100vw)"
    >
      <div v-if="detailLoading" class="drawer-loading">加载中...</div>
      <template v-else-if="detail">
        <div class="detail-band">
          <div>
            <span>订单号</span>
            <strong class="mono">{{ detail.orderNo }}</strong>
          </div>
          <div>
            <span>状态</span>
            <strong>{{ orderStatusMeta(detail.status).text }}</strong>
          </div>
          <div>
            <span>渠道 / 外部单号</span>
            <strong class="mono">{{ detail.channelCode }} / {{ detail.externalOrderNo }}</strong>
          </div>
          <div>
            <span>收件人</span>
            <strong>{{ detail.recipientName }} · {{ detail.recipientPhone }}</strong>
          </div>
          <div>
            <span>订单金额</span>
            <strong class="mono">{{ money(detail.totalAmount) }}</strong>
          </div>
          <div>
            <span>创建时间</span>
            <strong>{{ detail.createdAt }}</strong>
          </div>
        </div>
        <p class="detail-address">{{ detail.shippingAddress }}</p>

        <div class="drawer-section">
          <h3 class="section-title">订单明细</h3>
          <a-table
            :columns="[
              { title: 'SKU', key: 'sku' },
              { title: '购买', dataIndex: 'orderedQty', width: 75 },
              { title: '已分配', dataIndex: 'allocatedQty', width: 85 },
              { title: '已发货', dataIndex: 'shippedQty', width: 80 },
              { title: '单价', key: 'price', width: 100, align: 'right' },
            ]"
            :data-source="detail.lines"
            :pagination="false"
            row-key="id"
            size="small"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'sku'">
                <div class="cell-stack">
                  <strong>{{ record.skuCode }} · {{ record.skuName }}</strong>
                </div>
              </template>
              <template v-else-if="column.key === 'price'">
                <span class="mono">{{ money(record.unitPrice) }}</span>
              </template>
            </template>
          </a-table>
        </div>

        <div v-if="detail.allocations.length" class="drawer-section">
          <h3 class="section-title">库存分配</h3>
          <div class="allocation-list">
            <div v-for="allocation in detail.allocations" :key="allocation.id">
              <div class="cell-stack">
                <strong>{{ allocation.skuCode }} · {{ allocation.skuName }}</strong>
                <span>{{ allocation.warehouseName }} / {{ allocation.locationCode }}</span>
              </div>
              <span>{{ allocation.allocatedQty }} 件</span>
              <a-tag>{{ allocation.status }}</a-tag>
            </div>
          </div>
        </div>

        <div class="business-drawer-actions">
          <a-button
            v-if="detail.status === 'PENDING_ALLOCATION' && session.hasPermission('order:allocate')"
            type="primary"
            @click="runOrderAction(detail, 'allocate')"
          >
            <PackageSearch :size="15" />
            分配库存
          </a-button>
          <a-button
            v-if="['PENDING_ALLOCATION', 'ALLOCATED'].includes(detail.status) && session.hasPermission('order:cancel')"
            danger
            @click="runOrderAction(detail, 'cancel')"
          >
            取消订单
          </a-button>
        </div>
      </template>
    </a-drawer>

    <a-drawer
      v-model:open="importDetailOpen"
      title="导入批次详情"
      width="min(780px, 100vw)"
    >
      <div v-if="importDetailLoading" class="drawer-loading">加载中...</div>
      <template v-else-if="importDetail">
        <div class="detail-band">
          <div>
            <span>文件</span>
            <strong>{{ importDetail.batch.fileName }}</strong>
          </div>
          <div>
            <span>状态</span>
            <strong>{{ importStatusMeta(importDetail.batch.status).text }}</strong>
          </div>
          <div>
            <span>处理行数</span>
            <strong class="mono">
              {{ importDetail.batch.successRows }} / {{ importDetail.batch.totalRows }}
            </strong>
          </div>
          <div>
            <span>失败行数</span>
            <strong class="mono">{{ importDetail.batch.failedRows }}</strong>
          </div>
          <div>
            <span>创建时间</span>
            <strong>{{ importDetail.batch.createdAt }}</strong>
          </div>
          <div>
            <span>错误摘要</span>
            <strong>{{ importDetail.batch.errorSummary || '无错误' }}</strong>
          </div>
        </div>

        <div class="drawer-section">
          <h3 class="section-title">行级错误</h3>
          <a-table
            :columns="[
              { title: '行号', dataIndex: 'lineNumber', width: 70 },
              { title: '错误码', dataIndex: 'errorCode', width: 180 },
              { title: '说明', dataIndex: 'errorMessage' },
              { title: '脱敏内容', dataIndex: 'maskedContent', width: 210 },
            ]"
            :data-source="importDetail.errors"
            :pagination="false"
            row-key="id"
            size="small"
            :scroll="{ x: 760 }"
          />
        </div>
      </template>
    </a-drawer>
  </div>
</template>

<style scoped>
.order-tabs {
  padding: 0 16px;
}

.order-alert {
  margin: 14px 16px 0;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
}

.section-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 12px;
}

.csv-hint {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 10px 16px;
  border-bottom: 1px solid var(--line);
  background: var(--brand-50);
  color: var(--brand-700);
  font-size: 10px;
  line-height: 1.5;
}

.file-cell {
  display: flex;
  align-items: center;
  gap: 9px;
  color: var(--brand-700);
}

.summary-cell {
  display: block;
  max-width: 260px;
  overflow: hidden;
  color: var(--ink-500);
  font-size: 10px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.success-count {
  color: var(--brand-700);
}

.error-count {
  color: var(--danger);
}

.allocation-list {
  display: grid;
  gap: 1px;
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: 5px;
  background: var(--line);
}

.allocation-list > div {
  display: grid;
  grid-template-columns: 1fr 90px 100px;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  background: #ffffff;
  font-size: 11px;
}

.allocation-list > div > span:nth-child(2) {
  text-align: right;
}

.drawer-loading {
  padding: 40px;
  color: var(--ink-500);
  text-align: center;
}

@media (max-width: 700px) {
  .form-grid {
    grid-template-columns: 1fr;
  }
}
</style>
