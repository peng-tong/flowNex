<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import type { TablePaginationConfig } from 'ant-design-vue'
import {
  ArrowDownToLine,
  Boxes,
  Plus,
  RefreshCw,
  Search,
  SlidersHorizontal,
  Trash2,
  Warehouse,
} from '@lucide/vue'
import { ApiError } from '@/api/client'
import {
  inventoryApi,
  masterDataApi,
  type Adjustment,
  type Ledger,
  type MasterDataOptions,
  type Stock,
} from '@/api/business'
import { useSessionStore } from '@/stores/session'

type InventoryTab = 'stocks' | 'ledger' | 'adjustments'
type InventoryRow = Stock | Ledger | Adjustment

interface AdjustmentLineDraft {
  skuId?: string
  warehouseId?: string
  locationId?: string
  adjustmentQty: number
}

const session = useSessionStore()
const activeTab = ref<InventoryTab>('stocks')
const rows = ref<InventoryRow[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(20)
const skuFilter = ref<string | undefined>()
const warehouseFilter = ref<string | undefined>()
const locationFilter = ref<string | undefined>()
const ledgerType = ref<string | undefined>()
const loading = ref(false)
const pageError = ref('')
const options = ref<MasterDataOptions>({
  warehouses: [],
  locations: [],
  skus: [],
  suppliers: [],
})

const adjustmentOpen = ref(false)
const adjustmentError = ref('')
const savingAdjustment = ref(false)
const adjustmentForm = reactive({
  reason: '',
  lines: [newAdjustmentLine()] as AdjustmentLineDraft[],
})

const ledgerTypes = [
  { label: '采购入库', value: 'PURCHASE_RECEIPT' },
  { label: '订单发货', value: 'ORDER_SHIPMENT' },
  { label: '库存调整', value: 'ADJUSTMENT' },
]

const tableColumns = computed(() => {
  if (activeTab.value === 'stocks') {
    return [
      { title: 'SKU', key: 'sku', width: 240 },
      { title: '仓库', dataIndex: 'warehouseName', key: 'warehouseName', width: 130 },
      { title: '库位', key: 'location', width: 130 },
      { title: '在库', dataIndex: 'onHandQty', key: 'onHandQty', width: 90, align: 'right' as const },
      { title: '占用', dataIndex: 'allocatedQty', key: 'allocatedQty', width: 90, align: 'right' as const },
      { title: '可用', dataIndex: 'availableQty', key: 'availableQty', width: 100, align: 'right' as const },
    ]
  }
  if (activeTab.value === 'ledger') {
    return [
      { title: '类型', key: 'ledgerType', width: 110 },
      { title: 'SKU', key: 'sku', width: 220 },
      { title: '库位', key: 'location', width: 150 },
      { title: '变动', key: 'delta', width: 90, align: 'right' as const },
      { title: '库存前后', key: 'balance', width: 150, align: 'right' as const },
      { title: '来源单据', key: 'source', width: 190 },
      { title: '操作时间', dataIndex: 'createdAt', key: 'createdAt', width: 160 },
    ]
  }
  return [
    { title: '调整单号', key: 'adjustment', width: 200 },
    { title: '调整原因', dataIndex: 'reason', key: 'reason' },
    { title: '明细数', dataIndex: 'lineCount', key: 'lineCount', width: 80, align: 'right' as const },
    { title: '状态', key: 'status', width: 90 },
    { title: '创建时间', dataIndex: 'createdAt', key: 'createdAt', width: 160 },
  ]
})

const pagination = computed<TablePaginationConfig>(() => ({
  current: page.value,
  pageSize: pageSize.value,
  total: total.value,
  showSizeChanger: true,
  pageSizeOptions: ['10', '20', '50', '100'],
  showTotal: (count) => `共 ${count} 条`,
}))

const skuOptions = computed(() =>
  options.value.skus.map((sku) => ({
    label: `${sku.code} · ${sku.name}`,
    value: sku.id,
  })),
)
const warehouseOptions = computed(() =>
  options.value.warehouses.map((warehouse) => ({
    label: `${warehouse.code} · ${warehouse.name}`,
    value: warehouse.id,
  })),
)
const locationOptions = computed(() => {
  const selectedWarehouse = warehouseFilter.value
  return options.value.locations
    .filter(
      (location) =>
        !selectedWarehouse || location.warehouseId === selectedWarehouse,
    )
    .map((location) => ({
      label: `${location.code} · ${location.name}`,
      value: location.id,
    }))
})

function newAdjustmentLine(): AdjustmentLineDraft {
  return {
    skuId: undefined,
    warehouseId: undefined,
    locationId: undefined,
    adjustmentQty: 1,
  }
}

async function loadOptions(): Promise<void> {
  options.value = await masterDataApi.options()
}

async function loadRows(): Promise<void> {
  loading.value = true
  pageError.value = ''
  try {
    if (activeTab.value === 'stocks') {
      const result = await inventoryApi.stocks({
        skuId: skuFilter.value,
        warehouseId: warehouseFilter.value,
        locationId: locationFilter.value,
        page: page.value,
        pageSize: pageSize.value,
      })
      rows.value = result.items
      total.value = result.total
    } else if (activeTab.value === 'ledger') {
      const result = await inventoryApi.ledger({
        skuId: skuFilter.value,
        warehouseId: warehouseFilter.value,
        locationId: locationFilter.value,
        ledgerType: ledgerType.value,
        page: page.value,
        pageSize: pageSize.value,
      })
      rows.value = result.items
      total.value = result.total
    } else {
      const result = await inventoryApi.adjustments({
        page: page.value,
        pageSize: pageSize.value,
      })
      rows.value = result.items
      total.value = result.total
    }
  } catch (error) {
    pageError.value = messageOf(error)
  } finally {
    loading.value = false
  }
}

function changeTab(key: string | number): void {
  activeTab.value = String(key) as InventoryTab
  page.value = 1
  resetFilters()
}

function search(): void {
  page.value = 1
  void loadRows()
}

function resetFilters(): void {
  skuFilter.value = undefined
  warehouseFilter.value = undefined
  locationFilter.value = undefined
  ledgerType.value = undefined
  page.value = 1
  void loadRows()
}

function handleWarehouseChange(): void {
  locationFilter.value = undefined
}

function handleTableChange(next: TablePaginationConfig): void {
  page.value = next.current || 1
  pageSize.value = next.pageSize || 20
  void loadRows()
}

function openAdjustment(): void {
  adjustmentError.value = ''
  adjustmentForm.reason = ''
  adjustmentForm.lines = [newAdjustmentLine()]
  adjustmentOpen.value = true
}

function addAdjustmentLine(): void {
  adjustmentForm.lines.push(newAdjustmentLine())
}

function removeAdjustmentLine(index: number): void {
  if (adjustmentForm.lines.length === 1) return
  adjustmentForm.lines.splice(index, 1)
}

function adjustmentLocations(line: AdjustmentLineDraft) {
  return options.value.locations
    .filter(
      (location) =>
        !line.warehouseId || location.warehouseId === line.warehouseId,
    )
    .map((location) => ({
      label: `${location.code} · ${location.name}`,
      value: location.id,
    }))
}

function locationWarehouseChanged(line: AdjustmentLineDraft): void {
  line.locationId = undefined
}

async function saveAdjustment(): Promise<void> {
  adjustmentError.value = ''
  if (!adjustmentForm.reason.trim()) {
    adjustmentError.value = '请填写调整原因'
    return
  }
  if (
    adjustmentForm.lines.some(
      (line) =>
        !line.skuId ||
        !line.warehouseId ||
        !line.locationId ||
        !line.adjustmentQty,
    )
  ) {
    adjustmentError.value = '请完整填写每条调整明细'
    return
  }

  savingAdjustment.value = true
  try {
    await inventoryApi.createAdjustment({
      reason: adjustmentForm.reason.trim(),
      lines: adjustmentForm.lines.map((line) => ({
        skuId: line.skuId!,
        warehouseId: line.warehouseId!,
        locationId: line.locationId!,
        adjustmentQty: line.adjustmentQty,
      })),
    })
    adjustmentOpen.value = false
    message.success('库存调整已过账')
    activeTab.value = 'adjustments'
    await loadRows()
  } catch (error) {
    adjustmentError.value = messageOf(error)
  } finally {
    savingAdjustment.value = false
  }
}

function ledgerMeta(type: string): { text: string; color: string } {
  const map: Record<string, { text: string; color: string }> = {
    PURCHASE_RECEIPT: { text: '采购入库', color: 'green' },
    ORDER_SHIPMENT: { text: '订单发货', color: 'blue' },
    ADJUSTMENT: { text: '库存调整', color: 'orange' },
  }
  return map[type] || { text: type, color: 'default' }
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
          <Warehouse :size="14" />
          Inventory
        </div>
        <h1 class="page-title">库存管理</h1>
        <p class="page-subtitle">
          查看库位实时库存、占用数量与完整流水；调整必须填写原因并立即过账。
        </p>
      </div>
      <div class="business-actions">
        <a-button
          v-if="session.hasPermission('inventory:adjust')"
          type="primary"
          @click="openAdjustment"
        >
          <template #icon><SlidersHorizontal :size="16" /></template>
          库存调整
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
      <a-tabs :active-key="activeTab" class="inventory-tabs" @change="changeTab">
        <a-tab-pane key="stocks" tab="库位库存" />
        <a-tab-pane key="ledger" tab="库存流水" />
        <a-tab-pane
          v-if="session.hasPermission('inventory:adjust')"
          key="adjustments"
          tab="调整记录"
        />
      </a-tabs>

      <div class="business-toolbar">
        <div v-if="activeTab !== 'adjustments'" class="business-filters">
          <a-select
            v-model:value="skuFilter"
            allow-clear
            show-search
            option-filter-prop="label"
            class="business-filter-wide"
            placeholder="全部 SKU"
            :options="skuOptions"
          />
          <a-select
            v-model:value="warehouseFilter"
            allow-clear
            class="business-filter-select"
            placeholder="全部仓库"
            :options="warehouseOptions"
            @change="handleWarehouseChange"
          />
          <a-select
            v-model:value="locationFilter"
            allow-clear
            show-search
            option-filter-prop="label"
            class="business-filter-select"
            placeholder="全部库位"
            :options="locationOptions"
          />
          <a-select
            v-if="activeTab === 'ledger'"
            v-model:value="ledgerType"
            allow-clear
            class="business-filter-select"
            placeholder="全部类型"
            :options="ledgerTypes"
          />
          <a-button @click="search">查询</a-button>
          <a-button @click="resetFilters">重置</a-button>
        </div>
        <span v-else class="toolbar-note">库存调整记录不可修改或删除</span>
        <a-tooltip title="刷新列表">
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
        :scroll="{ x: activeTab === 'ledger' ? 1080 : 760 }"
        row-key="id"
        size="middle"
        @change="handleTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'sku'">
            <div class="cell-stack">
              <strong>{{ record.skuCode }} · {{ record.skuName }}</strong>
            </div>
          </template>
          <template v-else-if="column.key === 'location'">
            <span class="mono">{{ record.locationCode }}</span>
          </template>
          <template v-else-if="column.key === 'onHandQty'">
            <strong class="mono">{{ record.onHandQty }}</strong>
          </template>
          <template v-else-if="column.key === 'allocatedQty'">
            <span class="mono">{{ record.allocatedQty }}</span>
          </template>
          <template v-else-if="column.key === 'availableQty'">
            <strong class="mono available-qty">{{ record.availableQty }}</strong>
          </template>
          <template v-else-if="column.key === 'ledgerType'">
            <a-tag :color="ledgerMeta(record.ledgerType).color">
              {{ ledgerMeta(record.ledgerType).text }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'delta'">
            <strong
              class="mono"
              :class="record.quantityDelta > 0 ? 'delta-up' : 'delta-down'"
            >
              {{ record.quantityDelta > 0 ? '+' : '' }}{{ record.quantityDelta }}
            </strong>
          </template>
          <template v-else-if="column.key === 'balance'">
            <span class="mono">
              {{ record.beforeOnHandQty }} → {{ record.afterOnHandQty }}
            </span>
          </template>
          <template v-else-if="column.key === 'source'">
            <div class="cell-stack">
              <strong class="mono">{{ record.sourceDocNo }}</strong>
              <span>{{ record.sourceDocType }} · {{ record.operatorName }}</span>
            </div>
          </template>
          <template v-else-if="column.key === 'adjustment'">
            <div class="cell-stack">
              <strong class="mono">{{ record.adjustmentNo }}</strong>
              <span>{{ record.status }}</span>
            </div>
          </template>
          <template v-else-if="column.key === 'status'">
            <a-tag color="success">已过账</a-tag>
          </template>
        </template>
      </a-table>
    </section>

    <a-drawer
      v-model:open="adjustmentOpen"
      title="库存调整"
      width="min(780px, 100vw)"
      destroy-on-close
    >
      <a-alert
        v-if="adjustmentError"
        class="business-alert"
        type="error"
        show-icon
        :message="adjustmentError"
      />

      <a-form layout="vertical">
        <a-form-item label="调整原因" required>
          <a-textarea
            v-model:value="adjustmentForm.reason"
            :rows="3"
            :maxlength="500"
            show-count
            placeholder="例如盘点差异、破损报废或历史数据修正"
          />
        </a-form-item>

        <div class="drawer-section">
          <div class="section-row">
            <div>
              <h3 class="section-title">调整明细</h3>
              <p class="section-caption">正数增加库存，负数减少库存</p>
            </div>
            <a-button size="small" @click="addAdjustmentLine">
              <template #icon><Plus :size="14" /></template>
              添加明细
            </a-button>
          </div>

          <div
            v-for="(line, index) in adjustmentForm.lines"
            :key="index"
            class="adjustment-line"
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
            <a-form-item label="仓库">
              <a-select
                v-model:value="line.warehouseId"
                :options="warehouseOptions"
                placeholder="选择仓库"
                @change="locationWarehouseChanged(line)"
              />
            </a-form-item>
            <a-form-item label="库位">
              <a-select
                v-model:value="line.locationId"
                show-search
                option-filter-prop="label"
                :options="adjustmentLocations(line)"
                placeholder="选择库位"
              />
            </a-form-item>
            <a-form-item label="数量">
              <a-input-number
                v-model:value="line.adjustmentQty"
                :precision="0"
                style="width: 100%"
              />
            </a-form-item>
            <a-button
              type="text"
              danger
              :disabled="adjustmentForm.lines.length === 1"
              @click="removeAdjustmentLine(index)"
            >
              <Trash2 :size="15" />
            </a-button>
          </div>
        </div>
      </a-form>

      <div class="business-drawer-actions">
        <a-button @click="adjustmentOpen = false">取消</a-button>
        <a-button
          type="primary"
          :loading="savingAdjustment"
          @click="saveAdjustment"
        >
          <ArrowDownToLine :size="15" />
          确认过账
        </a-button>
      </div>
    </a-drawer>
  </div>
</template>

<style scoped>
.inventory-tabs {
  padding: 0 16px;
}

.toolbar-note {
  color: var(--ink-500);
  font-size: 11px;
}

.available-qty,
.delta-up {
  color: var(--brand-700);
}

.delta-down {
  color: var(--danger);
}

.section-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 12px;
}

.adjustment-line {
  display: grid;
  grid-template-columns: minmax(180px, 1.3fr) 130px 140px 100px 32px;
  align-items: end;
  gap: 8px;
  margin-bottom: 9px;
  padding: 10px;
  border: 1px solid var(--line);
  border-radius: 6px;
  background: #fafbfa;
}

.adjustment-line :deep(.ant-form-item) {
  margin-bottom: 0;
}

.adjustment-line .ant-btn {
  margin-bottom: 1px;
}

@media (max-width: 820px) {
  .adjustment-line {
    grid-template-columns: 1fr 1fr;
  }
}
</style>
