<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message, Modal } from 'ant-design-vue'
import type { TablePaginationConfig } from 'ant-design-vue'
import {
  Check,
  ClipboardList,
  Plus,
  RefreshCw,
  RotateCcw,
  Search,
  Send,
  ShoppingCart,
  Trash2,
  Truck,
  X,
} from '@lucide/vue'
import { ApiError } from '@/api/client'
import {
  masterDataApi,
  procurementApi,
  type MasterDataOptions,
  type PurchaseOrderDetail,
  type PurchaseOrderSummary,
  type PurchaseStatus,
} from '@/api/business'
import { useSessionStore } from '@/stores/session'

interface PurchaseLineDraft {
  skuId?: string
  orderedQty: number
  unitPrice: number
}

interface ReceiptLineDraft {
  purchaseOrderLineId: string
  skuCode: string
  skuName: string
  remainingQty: number
  receivedQty: number
  targetLocationId?: string
}

const session = useSessionStore()
const rows = ref<PurchaseOrderSummary[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(20)
const keyword = ref('')
const statusFilter = ref<string | undefined>()
const loading = ref(false)
const pageError = ref('')
const options = ref<MasterDataOptions>({
  warehouses: [],
  locations: [],
  skus: [],
  suppliers: [],
})

const createOpen = ref(false)
const createError = ref('')
const creating = ref(false)
const createForm = reactive({
  supplierId: undefined as string | undefined,
  warehouseId: undefined as string | undefined,
  lines: [newLine()] as PurchaseLineDraft[],
})

const detailOpen = ref(false)
const detailLoading = ref(false)
const detail = ref<PurchaseOrderDetail | null>(null)

const rejectOpen = ref(false)
const rejectReason = ref('')
const rejecting = ref(false)
const rejectTarget = ref<PurchaseOrderSummary | null>(null)

const receiveOpen = ref(false)
const receiving = ref(false)
const receiveError = ref('')
const receiveTarget = ref<PurchaseOrderDetail | null>(null)
const receiveLines = ref<ReceiptLineDraft[]>([])

const statusOptions = [
  { label: '草稿', value: 'DRAFT' },
  { label: '待审核', value: 'PENDING_APPROVAL' },
  { label: '已审核', value: 'APPROVED' },
  { label: '收货中', value: 'RECEIVING' },
  { label: '已完成', value: 'COMPLETED' },
  { label: '已驳回', value: 'REJECTED' },
  { label: '已取消', value: 'CANCELLED' },
]

const tableColumns = [
  { title: '采购单', key: 'order', width: 220 },
  { title: '供应商', dataIndex: 'supplierName', key: 'supplierName', width: 160 },
  { title: '收货仓库', dataIndex: 'warehouseName', key: 'warehouseName', width: 130 },
  { title: '状态', key: 'status', width: 100 },
  { title: '金额', key: 'amount', width: 120, align: 'right' as const },
  { title: '创建时间', dataIndex: 'createdAt', key: 'createdAt', width: 160 },
  { title: '', key: 'action', width: 190, align: 'right' as const },
]

const pagination = computed<TablePaginationConfig>(() => ({
  current: page.value,
  pageSize: pageSize.value,
  total: total.value,
  showSizeChanger: true,
  pageSizeOptions: ['10', '20', '50', '100'],
  showTotal: (count) => `共 ${count} 张采购单`,
}))
const skuOptions = computed(() =>
  options.value.skus.map((sku) => ({
    label: `${sku.code} · ${sku.name}${sku.detail ? ` / ${sku.detail}` : ''}`,
    value: sku.id,
  })),
)
const supplierOptions = computed(() =>
  options.value.suppliers.map((supplier) => ({
    label: `${supplier.code} · ${supplier.name}`,
    value: supplier.id,
  })),
)
const warehouseOptions = computed(() =>
  options.value.warehouses.map((warehouse) => ({
    label: `${warehouse.code} · ${warehouse.name}`,
    value: warehouse.id,
  })),
)
const receiveLocationOptions = computed(() => {
  const warehouseId = receiveTarget.value?.warehouseId
  return options.value.locations
    .filter((location) => !warehouseId || location.warehouseId === warehouseId)
    .map((location) => ({
      label: `${location.code} · ${location.name}`,
      value: location.id,
    }))
})
const createAmount = computed(() =>
  createForm.lines.reduce(
    (sum, line) => sum + (line.orderedQty || 0) * (line.unitPrice || 0),
    0,
  ),
)

function newLine(): PurchaseLineDraft {
  return {
    skuId: undefined,
    orderedQty: 1,
    unitPrice: 0,
  }
}

async function loadOptions(): Promise<void> {
  options.value = await masterDataApi.options()
}

async function loadRows(): Promise<void> {
  loading.value = true
  pageError.value = ''
  try {
    const result = await procurementApi.list({
      keyword: keyword.value.trim(),
      status: statusFilter.value,
      page: page.value,
      pageSize: pageSize.value,
    })
    rows.value = result.items
    total.value = result.total
  } catch (error) {
    pageError.value = messageOf(error)
  } finally {
    loading.value = false
  }
}

function search(): void {
  page.value = 1
  void loadRows()
}

function resetFilters(): void {
  keyword.value = ''
  statusFilter.value = undefined
  page.value = 1
  void loadRows()
}

function handleTableChange(next: TablePaginationConfig): void {
  page.value = next.current || 1
  pageSize.value = next.pageSize || 20
  void loadRows()
}

function openCreate(): void {
  createError.value = ''
  createForm.supplierId = options.value.suppliers[0]?.id
  createForm.warehouseId = options.value.warehouses[0]?.id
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

async function createPurchaseOrder(): Promise<void> {
  createError.value = ''
  if (!createForm.supplierId) {
    createError.value = '请选择供应商'
    return
  }
  if (!createForm.warehouseId) {
    createError.value = '请选择收货仓库'
    return
  }
  if (
    createForm.lines.some(
      (line) => !line.skuId || !line.orderedQty || line.unitPrice == null,
    )
  ) {
    createError.value = '请完整填写采购明细'
    return
  }
  const skuIds = createForm.lines.map((line) => line.skuId)
  if (new Set(skuIds).size !== skuIds.length) {
    createError.value = '同一 SKU 只能出现一次'
    return
  }

  creating.value = true
  try {
    const created = await procurementApi.create({
      supplierId: createForm.supplierId,
      warehouseId: createForm.warehouseId,
      lines: createForm.lines.map((line) => ({
        skuId: line.skuId!,
        orderedQty: line.orderedQty,
        unitPrice: line.unitPrice,
      })),
    })
    createOpen.value = false
    message.success('采购单已创建')
    await loadRows()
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
    detail.value = await procurementApi.detail(id)
  } catch (error) {
    message.error(messageOf(error))
    detailOpen.value = false
  } finally {
    detailLoading.value = false
  }
}

async function refreshDetail(id: string): Promise<void> {
  detail.value = await procurementApi.detail(id)
  await loadRows()
}

function runAction(
  row: PurchaseOrderSummary,
  action: 'submit' | 'withdraw' | 'approve' | 'cancel',
): void {
  const labels = {
    submit: '提交审核',
    withdraw: '撤回到草稿',
    approve: '审核通过',
    cancel: '取消采购单',
  }
  Modal.confirm({
    title: labels[action],
    content: `确认对 ${row.orderNo} 执行此操作？`,
    okText: '确认',
    cancelText: '返回',
    async onOk() {
      try {
        if (action === 'submit') await procurementApi.submit(row.id)
        if (action === 'withdraw') await procurementApi.withdraw(row.id)
        if (action === 'approve') await procurementApi.approve(row.id)
        if (action === 'cancel') await procurementApi.cancel(row.id)
        message.success('操作成功')
        await refreshDetail(row.id)
      } catch (error) {
        message.error(messageOf(error))
        throw error
      }
    },
  })
}

function openReject(row: PurchaseOrderSummary): void {
  rejectTarget.value = row
  rejectReason.value = ''
  rejectOpen.value = true
}

async function submitReject(): Promise<void> {
  if (!rejectTarget.value || !rejectReason.value.trim()) {
    message.warning('请填写驳回原因')
    return
  }
  rejecting.value = true
  try {
    await procurementApi.reject(
      rejectTarget.value.id,
      rejectReason.value.trim(),
    )
    rejectOpen.value = false
    message.success('采购单已驳回')
    await refreshDetail(rejectTarget.value.id)
  } catch (error) {
    message.error(messageOf(error))
  } finally {
    rejecting.value = false
  }
}

async function openReceive(row: PurchaseOrderSummary): Promise<void> {
  receiveError.value = ''
  try {
    const purchase = await procurementApi.detail(row.id)
    receiveTarget.value = purchase
    const defaultLocation = options.value.locations.find(
      (location) => location.warehouseId === purchase.warehouseId,
    )
    receiveLines.value = purchase.lines
      .filter((line) => line.receivedQty < line.orderedQty)
      .map((line) => ({
        purchaseOrderLineId: line.id,
        skuCode: line.skuCode,
        skuName: line.skuName,
        remainingQty: line.orderedQty - line.receivedQty,
        receivedQty: line.orderedQty - line.receivedQty,
        targetLocationId: defaultLocation?.id,
      }))
    receiveOpen.value = true
  } catch (error) {
    message.error(messageOf(error))
  }
}

async function submitReceipt(): Promise<void> {
  if (!receiveTarget.value) return
  const lines = receiveLines.value.filter((line) => line.receivedQty > 0)
  if (lines.length === 0) {
    receiveError.value = '至少填写一条收货数量'
    return
  }
  if (lines.some((line) => !line.targetLocationId)) {
    receiveError.value = '请选择每条收货明细的目标库位'
    return
  }
  if (lines.some((line) => line.receivedQty > line.remainingQty)) {
    receiveError.value = '实收数量不能超过剩余待收数量'
    return
  }

  receiving.value = true
  receiveError.value = ''
  try {
    const result = await procurementApi.receive(
      receiveTarget.value.id,
      lines.map((line) => ({
        purchaseOrderLineId: line.purchaseOrderLineId,
        receivedQty: line.receivedQty,
        targetLocationId: line.targetLocationId!,
      })),
    )
    receiveOpen.value = false
    message.success(`收货单 ${result.receiptNo} 已入账`)
    await refreshDetail(receiveTarget.value.id)
  } catch (error) {
    receiveError.value = messageOf(error)
  } finally {
    receiving.value = false
  }
}

function canSubmit(row: PurchaseOrderSummary): boolean {
  return (
    row.status === 'DRAFT' && session.hasPermission('purchase:submit')
  )
}

function canWithdraw(row: PurchaseOrderSummary): boolean {
  return (
    row.status === 'PENDING_APPROVAL' &&
    session.hasPermission('purchase:submit')
  )
}

function canApprove(row: PurchaseOrderSummary): boolean {
  return (
    row.status === 'PENDING_APPROVAL' &&
    session.hasPermission('purchase:approve')
  )
}

function canReceive(row: PurchaseOrderSummary): boolean {
  return (
    ['APPROVED', 'RECEIVING'].includes(row.status) &&
    session.hasPermission('purchase:receive')
  )
}

function canCancel(row: PurchaseOrderSummary): boolean {
  return (
    ['DRAFT', 'APPROVED'].includes(row.status) &&
    (session.hasPermission('purchase:create') ||
      session.hasPermission('purchase:approve'))
  )
}

function statusMeta(status: PurchaseStatus): { text: string; color: string } {
  const map: Record<PurchaseStatus, { text: string; color: string }> = {
    DRAFT: { text: '草稿', color: 'default' },
    PENDING_APPROVAL: { text: '待审核', color: 'processing' },
    APPROVED: { text: '已审核', color: 'cyan' },
    RECEIVING: { text: '收货中', color: 'orange' },
    COMPLETED: { text: '已完成', color: 'success' },
    REJECTED: { text: '已驳回', color: 'error' },
    CANCELLED: { text: '已取消', color: 'default' },
  }
  return map[status]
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
    await Promise.all([loadOptions(), loadRows()])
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
          <ShoppingCart :size="14" />
          Procurement
        </div>
        <h1 class="page-title">采购管理</h1>
        <p class="page-subtitle">
          从采购申请到审核、分批收货和库位上架，形成可追溯的入库链路。
        </p>
      </div>
      <div class="business-actions">
        <a-button
          v-if="session.hasPermission('purchase:create')"
          type="primary"
          @click="openCreate"
        >
          <template #icon><Plus :size="16" /></template>
          新建采购单
        </a-button>
      </div>
    </header>

    <a-alert
      v-if="pageError"
      class="business-alert"
      type="error"
      show-icon
      closable
      :message="pageError"
      @close="pageError = ''"
    />

    <section class="business-surface">
      <div class="business-toolbar">
        <div class="business-filters">
          <a-input
            v-model:value="keyword"
            allow-clear
            placeholder="搜索采购单号、供应商"
            @press-enter="search"
          >
            <template #prefix><Search :size="15" /></template>
          </a-input>
          <a-select
            v-model:value="statusFilter"
            allow-clear
            class="business-filter-select"
            placeholder="全部状态"
            :options="statusOptions"
          />
          <a-button @click="search">查询</a-button>
          <a-button @click="resetFilters">重置</a-button>
        </div>
        <a-tooltip title="刷新采购单">
          <a-button :loading="loading" @click="loadRows">
            <template #icon><RefreshCw :size="15" /></template>
          </a-button>
        </a-tooltip>
      </div>

      <a-table
        :columns="tableColumns"
        :data-source="rows"
        :loading="loading"
        :pagination="pagination"
        :scroll="{ x: 1100 }"
        row-key="id"
        size="middle"
        @change="handleTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'order'">
            <div class="cell-stack">
              <strong class="mono">{{ record.orderNo }}</strong>
              <span>{{ record.lineCount }} 条明细</span>
            </div>
          </template>
          <template v-else-if="column.key === 'status'">
            <a-tag :color="statusMeta(record.status).color">
              {{ statusMeta(record.status).text }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'amount'">
            <span class="mono">{{ money(record.totalAmount) }}</span>
          </template>
          <template v-else-if="column.key === 'action'">
            <div class="table-actions">
              <a-button type="link" size="small" @click="openDetail(record.id)">
                详情
              </a-button>
              <a-button
                v-if="canSubmit(record)"
                type="link"
                size="small"
                @click="runAction(record, 'submit')"
              >
                提交
              </a-button>
              <a-button
                v-if="canWithdraw(record)"
                type="link"
                size="small"
                @click="runAction(record, 'withdraw')"
              >
                撤回
              </a-button>
              <a-button
                v-if="canApprove(record)"
                type="link"
                size="small"
                @click="runAction(record, 'approve')"
              >
                通过
              </a-button>
              <a-button
                v-if="canApprove(record)"
                type="link"
                size="small"
                danger
                @click="openReject(record)"
              >
                驳回
              </a-button>
              <a-button
                v-if="canReceive(record)"
                type="link"
                size="small"
                @click="openReceive(record)"
              >
                收货
              </a-button>
              <a-button
                v-if="canCancel(record)"
                type="link"
                size="small"
                danger
                @click="runAction(record, 'cancel')"
              >
                取消
              </a-button>
            </div>
          </template>
        </template>
      </a-table>
    </section>

    <a-drawer
      v-model:open="createOpen"
      title="新建采购单"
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
        <div class="form-grid">
          <a-form-item label="供应商" required>
            <a-select
              v-model:value="createForm.supplierId"
              show-search
              option-filter-prop="label"
              :options="supplierOptions"
              placeholder="选择供应商"
            />
          </a-form-item>
          <a-form-item label="收货仓库" required>
            <a-select
              v-model:value="createForm.warehouseId"
              :options="warehouseOptions"
              placeholder="选择仓库"
            />
          </a-form-item>
        </div>

        <div class="drawer-section">
          <div class="section-row">
            <div>
              <h3 class="section-title">采购明细</h3>
              <p class="section-caption">同一 SKU 只能添加一次</p>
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
            <span>预计金额 <strong>{{ money(createAmount) }}</strong></span>
            <span>明细数量 <strong>{{ createForm.lines.length }}</strong></span>
          </div>
        </div>
      </a-form>

      <div class="business-drawer-actions">
        <a-button @click="createOpen = false">取消</a-button>
        <a-button type="primary" :loading="creating" @click="createPurchaseOrder">
          创建采购单
        </a-button>
      </div>
    </a-drawer>

    <a-drawer
      v-model:open="detailOpen"
      title="采购单详情"
      width="min(760px, 100vw)"
    >
      <div v-if="detailLoading" class="drawer-loading">加载中...</div>
      <template v-else-if="detail">
        <div class="detail-band">
          <div>
            <span>采购单号</span>
            <strong class="mono">{{ detail.orderNo }}</strong>
          </div>
          <div>
            <span>状态</span>
            <strong>{{ statusMeta(detail.status).text }}</strong>
          </div>
          <div>
            <span>供应商</span>
            <strong>{{ detail.supplierName }}</strong>
          </div>
          <div>
            <span>收货仓库</span>
            <strong>{{ detail.warehouseName }}</strong>
          </div>
          <div>
            <span>采购金额</span>
            <strong class="mono">{{ money(detail.totalAmount) }}</strong>
          </div>
          <div>
            <span>创建时间</span>
            <strong>{{ detail.createdAt }}</strong>
          </div>
        </div>

        <p v-if="detail.rejectionReason" class="rejection-note">
          驳回原因：{{ detail.rejectionReason }}
        </p>

        <div class="drawer-section">
          <h3 class="section-title">采购明细</h3>
          <a-table
            :columns="[
              { title: 'SKU', key: 'sku' },
              { title: '采购数量', dataIndex: 'orderedQty', width: 100 },
              { title: '已收货', dataIndex: 'receivedQty', width: 90 },
              { title: '单价', key: 'price', width: 110, align: 'right' },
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

        <div v-if="detail.receipts.length" class="drawer-section">
          <h3 class="section-title">收货记录</h3>
          <div class="receipt-list">
            <div v-for="receipt in detail.receipts" :key="receipt.id">
              <strong class="mono">{{ receipt.receiptNo }}</strong>
              <span>{{ receipt.receivedAt }}</span>
              <span>{{ receipt.totalQty }} 件</span>
            </div>
          </div>
        </div>

        <div class="business-drawer-actions">
          <a-button
            v-if="canSubmit(detail)"
            type="primary"
            @click="runAction(detail, 'submit')"
          >
            <Send :size="14" />
            提交审核
          </a-button>
          <a-button
            v-if="canWithdraw(detail)"
            @click="runAction(detail, 'withdraw')"
          >
            <RotateCcw :size="14" />
            撤回
          </a-button>
          <a-button
            v-if="canApprove(detail)"
            type="primary"
            @click="runAction(detail, 'approve')"
          >
            <Check :size="14" />
            审核通过
          </a-button>
          <a-button
            v-if="canApprove(detail)"
            danger
            @click="openReject(detail)"
          >
            <X :size="14" />
            驳回
          </a-button>
          <a-button
            v-if="canReceive(detail)"
            type="primary"
            @click="openReceive(detail)"
          >
            <Truck :size="14" />
            收货
          </a-button>
        </div>
      </template>
    </a-drawer>

    <a-drawer
      v-model:open="rejectOpen"
      title="驳回采购单"
      width="min(420px, 100vw)"
    >
      <a-form layout="vertical">
        <a-form-item label="驳回原因" required>
          <a-textarea
            v-model:value="rejectReason"
            :rows="4"
            :maxlength="500"
            show-count
            placeholder="说明需要修改或补充的内容"
          />
        </a-form-item>
      </a-form>
      <div class="business-drawer-actions">
        <a-button @click="rejectOpen = false">取消</a-button>
        <a-button danger :loading="rejecting" @click="submitReject">
          确认驳回
        </a-button>
      </div>
    </a-drawer>

    <a-drawer
      v-model:open="receiveOpen"
      title="采购收货"
      width="min(760px, 100vw)"
      destroy-on-close
    >
      <a-alert
        v-if="receiveError"
        class="business-alert"
        type="error"
        show-icon
        :message="receiveError"
      />
      <div class="receive-head">
        <div>
          <span>采购单</span>
          <strong class="mono">{{ receiveTarget?.orderNo }}</strong>
        </div>
        <div>
          <span>收货仓库</span>
          <strong>{{ receiveTarget?.warehouseName }}</strong>
        </div>
      </div>

      <div
        v-for="line in receiveLines"
        :key="line.purchaseOrderLineId"
        class="receive-line"
      >
        <div class="cell-stack">
          <strong>{{ line.skuCode }} · {{ line.skuName }}</strong>
          <span>剩余待收 {{ line.remainingQty }}</span>
        </div>
        <a-input-number
          v-model:value="line.receivedQty"
          :min="0"
          :max="line.remainingQty"
          :precision="0"
        />
        <a-select
          v-model:value="line.targetLocationId"
          :options="receiveLocationOptions"
          placeholder="目标库位"
        />
      </div>

      <div class="business-drawer-actions">
        <a-button @click="receiveOpen = false">取消</a-button>
        <a-button type="primary" :loading="receiving" @click="submitReceipt">
          确认收货入库
        </a-button>
      </div>
    </a-drawer>
  </div>
</template>

<style scoped>
.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
}

.section-row,
.receive-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.section-row {
  margin-bottom: 12px;
}

.rejection-note {
  margin: 0 0 16px;
  padding: 10px 12px;
  border: 1px solid #efd9d9;
  border-radius: 5px;
  background: var(--danger-bg);
  color: var(--danger);
  font-size: 12px;
}

.receipt-list {
  display: grid;
  gap: 1px;
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: 5px;
  background: var(--line);
}

.receipt-list > div {
  display: grid;
  grid-template-columns: 1fr 1fr 90px;
  gap: 12px;
  padding: 10px 12px;
  background: #ffffff;
  font-size: 11px;
}

.receipt-list span:last-child {
  text-align: right;
}

.drawer-loading {
  padding: 40px;
  color: var(--ink-500);
  text-align: center;
}

.receive-head {
  margin-bottom: 16px;
  padding: 12px 14px;
  background: #f7f9f8;
}

.receive-head > div {
  display: grid;
  gap: 2px;
}

.receive-head span {
  color: var(--ink-500);
  font-size: 10px;
}

.receive-line {
  display: grid;
  grid-template-columns: minmax(180px, 1fr) 120px 210px;
  align-items: center;
  gap: 12px;
  margin-bottom: 9px;
  padding: 11px 12px;
  border: 1px solid var(--line);
  border-radius: 5px;
}

@media (max-width: 700px) {
  .form-grid,
  .receive-line {
    grid-template-columns: 1fr;
  }
}
</style>
