<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import type { TablePaginationConfig } from 'ant-design-vue'
import {
  Barcode,
  Boxes,
  MapPin,
  Package,
  Pencil,
  Plus,
  RefreshCw,
  Search,
  Truck,
  Warehouse as WarehouseIcon,
} from '@lucide/vue'
import { ApiError } from '@/api/client'
import {
  masterDataApi,
  type Location,
  type MasterDataOptions,
  type OptionItem,
  type Product,
  type Sku,
  type Status,
  type Supplier,
  type Warehouse,
} from '@/api/business'
import { useSessionStore } from '@/stores/session'

type MasterRow = Warehouse | Location | Product | Sku | Supplier
type MasterTab = 'warehouses' | 'locations' | 'products' | 'skus' | 'suppliers'

const session = useSessionStore()
const activeTab = ref<MasterTab>('warehouses')
const rows = ref<MasterRow[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(20)
const keyword = ref('')
const statusFilter = ref<string | undefined>()
const warehouseFilter = ref<string | undefined>()
const productFilter = ref<string | undefined>()
const loading = ref(false)
const pageError = ref('')
const drawerOpen = ref(false)
const drawerError = ref('')
const saving = ref(false)
const editingId = ref<string | null>(null)
const options = ref<MasterDataOptions>({
  warehouses: [],
  locations: [],
  skus: [],
  suppliers: [],
})
const productOptions = ref<Product[]>([])

const form = reactive({
  code: '',
  name: '',
  status: 'ACTIVE' as Status,
  warehouseId: undefined as string | undefined,
  productId: undefined as string | undefined,
  specification: '',
  barcode: '',
  unit: '件',
  contactName: '',
  phone: '',
})

const allTabs = [
  {
    key: 'warehouses' as const,
    label: '仓库',
    icon: WarehouseIcon,
    permission: 'masterdata:manage',
  },
  {
    key: 'locations' as const,
    label: '库位',
    icon: MapPin,
    permission: 'masterdata:manage',
  },
  {
    key: 'products' as const,
    label: '商品',
    icon: Package,
    permission: 'masterdata:manage',
  },
  {
    key: 'skus' as const,
    label: 'SKU',
    icon: Barcode,
    permission: 'masterdata:manage',
  },
  {
    key: 'suppliers' as const,
    label: '供应商',
    icon: Truck,
    permission: 'supplier:manage',
  },
]

const visibleTabs = computed(() =>
  allTabs.filter((tab) => session.hasPermission(tab.permission)),
)
const activeDefinition = computed(
  () => allTabs.find((tab) => tab.key === activeTab.value) || allTabs[0],
)
const drawerTitle = computed(() => {
  const action = editingId.value ? '编辑' : '新建'
  return `${action}${activeDefinition.value.label}`
})
const canManageMasterData = computed(() =>
  session.hasPermission('masterdata:manage'),
)
const canManageSupplier = computed(() =>
  session.hasPermission('supplier:manage'),
)
const canCreateCurrent = computed(
  () =>
    (activeTab.value === 'suppliers' && canManageSupplier.value) ||
    (activeTab.value !== 'suppliers' && canManageMasterData.value),
)

const tableColumns = computed(() => {
  if (activeTab.value === 'warehouses') {
    return [
      { title: '仓库编码', dataIndex: 'code', key: 'code', width: 150 },
      { title: '仓库名称', dataIndex: 'name', key: 'name' },
      { title: '状态', key: 'status', width: 90 },
      { title: '', key: 'action', width: 76, align: 'right' as const },
    ]
  }
  if (activeTab.value === 'locations') {
    return [
      { title: '仓库', dataIndex: 'warehouseName', key: 'warehouseName', width: 150 },
      { title: '库位编码', dataIndex: 'code', key: 'code', width: 140 },
      { title: '库位名称', dataIndex: 'name', key: 'name' },
      { title: '状态', key: 'status', width: 90 },
      { title: '', key: 'action', width: 76, align: 'right' as const },
    ]
  }
  if (activeTab.value === 'products') {
    return [
      { title: '商品编码', dataIndex: 'code', key: 'code', width: 170 },
      { title: '商品名称', dataIndex: 'name', key: 'name' },
      { title: '状态', key: 'status', width: 90 },
      { title: '', key: 'action', width: 76, align: 'right' as const },
    ]
  }
  if (activeTab.value === 'skus') {
    return [
      { title: 'SKU', key: 'sku', width: 240 },
      { title: '所属商品', dataIndex: 'productName', key: 'productName', width: 160 },
      { title: '规格', dataIndex: 'specification', key: 'specification', width: 150 },
      { title: '条码', dataIndex: 'barcode', key: 'barcode', width: 150 },
      { title: '单位', dataIndex: 'unit', key: 'unit', width: 70 },
      { title: '状态', key: 'status', width: 90 },
      { title: '', key: 'action', width: 76, align: 'right' as const },
    ]
  }
  return [
    { title: '供应商', key: 'supplier', width: 260 },
    { title: '联系人', dataIndex: 'contactName', key: 'contactName', width: 150 },
    { title: '联系电话', dataIndex: 'phone', key: 'phone', width: 160 },
    { title: '状态', key: 'status', width: 90 },
    { title: '', key: 'action', width: 76, align: 'right' as const },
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

const statusOptions = [
  { label: '启用', value: 'ACTIVE' },
  { label: '停用', value: 'INACTIVE' },
]

const warehouseOptions = computed(() =>
  options.value.warehouses.map((item) => ({
    label: `${item.code} · ${item.name}`,
    value: item.id,
  })),
)
const productSelectOptions = computed(() =>
  productOptions.value.map((item) => ({
    label: `${item.code} · ${item.name}`,
    value: item.id,
  })),
)

async function loadOptions(): Promise<void> {
  options.value = await masterDataApi.options()
  if (canManageMasterData.value) {
    const products = await masterDataApi.products({
      page: 1,
      pageSize: 100,
      status: 'ACTIVE',
    })
    productOptions.value = products.items
  }
}

async function loadRows(): Promise<void> {
  loading.value = true
  pageError.value = ''
  try {
    const common = {
      page: page.value,
      pageSize: pageSize.value,
      keyword: keyword.value.trim(),
      status: statusFilter.value,
    }
    if (activeTab.value === 'warehouses') {
      rows.value = (await masterDataApi.warehouses(common)).items
    } else if (activeTab.value === 'locations') {
      const result = await masterDataApi.locations({
        ...common,
        warehouseId: warehouseFilter.value,
      })
      rows.value = result.items
      total.value = result.total
      return
    } else if (activeTab.value === 'products') {
      rows.value = (await masterDataApi.products(common)).items
    } else if (activeTab.value === 'skus') {
      const result = await masterDataApi.skus({
        ...common,
        productId: productFilter.value,
      })
      rows.value = result.items
      total.value = result.total
      return
    } else {
      rows.value = (await masterDataApi.suppliers(common)).items
    }

    const result = await loadTotalForCurrent(common)
    total.value = result
  } catch (error) {
    pageError.value = messageOf(error)
  } finally {
    loading.value = false
  }
}

async function loadTotalForCurrent(common: {
  page: number
  pageSize: number
  keyword: string
  status?: string
}): Promise<number> {
  if (activeTab.value === 'warehouses') {
    return (await masterDataApi.warehouses({ ...common, pageSize: 1 })).total
  }
  if (activeTab.value === 'products') {
    return (await masterDataApi.products({ ...common, pageSize: 1 })).total
  }
  return (await masterDataApi.suppliers({ ...common, pageSize: 1 })).total
}

function changeTab(key: string | number): void {
  activeTab.value = String(key) as MasterTab
  page.value = 1
  keyword.value = ''
  statusFilter.value = undefined
  warehouseFilter.value = undefined
  productFilter.value = undefined
  void loadRows()
}

function search(): void {
  page.value = 1
  void loadRows()
}

function resetFilters(): void {
  keyword.value = ''
  statusFilter.value = undefined
  warehouseFilter.value = undefined
  productFilter.value = undefined
  page.value = 1
  void loadRows()
}

function handleTableChange(next: TablePaginationConfig): void {
  page.value = next.current || 1
  pageSize.value = next.pageSize || 20
  void loadRows()
}

function resetForm(): void {
  form.code = ''
  form.name = ''
  form.status = 'ACTIVE'
  form.warehouseId = options.value.warehouses[0]?.id
  form.productId = productOptions.value[0]?.id
  form.specification = ''
  form.barcode = ''
  form.unit = '件'
  form.contactName = ''
  form.phone = ''
}

function openCreate(): void {
  editingId.value = null
  drawerError.value = ''
  resetForm()
  drawerOpen.value = true
}

function openEdit(row: MasterRow): void {
  editingId.value = row.id
  drawerError.value = ''
  resetForm()
  form.code = row.code
  form.name = row.name
  form.status = row.status
  if (activeTab.value === 'locations') {
    form.warehouseId = (row as Location).warehouseId
  }
  if (activeTab.value === 'skus') {
    const sku = row as Sku
    form.productId = sku.productId
    form.specification = sku.specification || ''
    form.barcode = sku.barcode || ''
    form.unit = sku.unit
  }
  if (activeTab.value === 'suppliers') {
    const supplier = row as Supplier
    form.contactName = supplier.contactName || ''
    form.phone = supplier.phone || ''
  }
  drawerOpen.value = true
}

async function save(): Promise<void> {
  if (saving.value) return
  drawerError.value = ''
  const validation = validateForm()
  if (validation) {
    drawerError.value = validation
    return
  }

  saving.value = true
  try {
    if (activeTab.value === 'warehouses') {
      const payload = {
        code: form.code.trim(),
        name: form.name.trim(),
        status: form.status,
      }
      if (editingId.value) {
        await masterDataApi.updateWarehouse(editingId.value, payload)
      } else {
        await masterDataApi.createWarehouse(payload)
      }
    } else if (activeTab.value === 'locations') {
      const payload = {
        warehouseId: form.warehouseId!,
        code: form.code.trim(),
        name: form.name.trim(),
        status: form.status,
      }
      if (editingId.value) {
        await masterDataApi.updateLocation(editingId.value, payload)
      } else {
        await masterDataApi.createLocation(payload)
      }
    } else if (activeTab.value === 'products') {
      const payload = {
        code: form.code.trim(),
        name: form.name.trim(),
        status: form.status,
      }
      if (editingId.value) {
        await masterDataApi.updateProduct(editingId.value, payload)
      } else {
        await masterDataApi.createProduct(payload)
      }
    } else if (activeTab.value === 'skus') {
      const payload = {
        productId: form.productId!,
        code: form.code.trim(),
        name: form.name.trim(),
        specification: form.specification.trim() || undefined,
        barcode: form.barcode.trim() || undefined,
        unit: form.unit.trim(),
        status: form.status,
      }
      if (editingId.value) {
        await masterDataApi.updateSku(editingId.value, payload)
      } else {
        await masterDataApi.createSku(payload)
      }
    } else {
      const payload = {
        code: form.code.trim(),
        name: form.name.trim(),
        contactName: form.contactName.trim() || undefined,
        phone: form.phone.trim() || undefined,
        status: form.status,
      }
      if (editingId.value) {
        await masterDataApi.updateSupplier(editingId.value, payload)
      } else {
        await masterDataApi.createSupplier(payload)
      }
    }
    message.success(editingId.value ? '修改已保存' : '创建成功')
    drawerOpen.value = false
    await Promise.all([loadRows(), loadOptions()])
  } catch (error) {
    drawerError.value = messageOf(error)
  } finally {
    saving.value = false
  }
}

function validateForm(): string {
  if (!form.code.trim()) return '请输入编码'
  if (!form.name.trim()) return '请输入名称'
  if (activeTab.value === 'locations' && !form.warehouseId) {
    return '请选择所属仓库'
  }
  if (activeTab.value === 'skus' && !form.productId) {
    return '请选择所属商品'
  }
  if (activeTab.value === 'skus' && !form.unit.trim()) {
    return '请输入计量单位'
  }
  return ''
}

function statusText(status: string): string {
  return status === 'ACTIVE' ? '启用' : '停用'
}

function messageOf(error: unknown): string {
  if (error instanceof ApiError) return error.message
  return '请求失败，请检查服务状态'
}

function optionDetail(item: OptionItem): string {
  return item.detail || item.code
}

onMounted(async () => {
  if (!visibleTabs.value.some((tab) => tab.key === activeTab.value)) {
    activeTab.value = (visibleTabs.value[0]?.key || 'suppliers') as MasterTab
  }
  try {
    await loadOptions()
    resetForm()
    await loadRows()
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
          <Boxes :size="14" />
          基础资料
        </div>
        <h1 class="page-title">主数据</h1>
        <p class="page-subtitle">
          维护仓库、库位、商品、SKU 与供应商，所有业务单据从这里取用启用数据。
        </p>
      </div>
      <div class="business-actions">
        <a-button
          v-if="canCreateCurrent"
          type="primary"
          @click="openCreate"
        >
          <template #icon><Plus :size="16" /></template>
          新建{{ activeDefinition.label }}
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
      <a-tabs
        :active-key="activeTab"
        class="master-tabs"
        @change="changeTab"
      >
        <a-tab-pane
          v-for="tab in visibleTabs"
          :key="tab.key"
          :tab="tab.label"
        />
      </a-tabs>

      <div class="business-toolbar">
        <div class="business-filters">
          <a-input
            v-model:value="keyword"
            allow-clear
            :placeholder="`搜索${activeDefinition.label}编码或名称`"
            @press-enter="search"
          >
            <template #prefix><Search :size="15" /></template>
          </a-input>
          <a-select
            v-if="activeTab === 'locations'"
            v-model:value="warehouseFilter"
            allow-clear
            class="business-filter-wide"
            placeholder="全部仓库"
            :options="warehouseOptions"
          />
          <a-select
            v-if="activeTab === 'skus'"
            v-model:value="productFilter"
            allow-clear
            class="business-filter-wide"
            placeholder="全部商品"
            :options="productSelectOptions"
          />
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
        :scroll="{ x: 820 }"
        row-key="id"
        size="middle"
        @change="handleTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'sku'">
            <div class="cell-stack">
              <strong>{{ record.code }} · {{ record.name }}</strong>
              <span class="mono">{{ record.barcode || '无条码' }}</span>
            </div>
          </template>
          <template v-else-if="column.key === 'supplier'">
            <div class="cell-stack">
              <strong>{{ record.name }}</strong>
              <span class="mono">{{ record.code }}</span>
            </div>
          </template>
          <template v-else-if="column.key === 'status'">
            <a-tag :color="record.status === 'ACTIVE' ? 'success' : 'default'">
              {{ statusText(record.status) }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'action'">
            <a-button
              type="link"
              size="small"
              @click="openEdit(record as MasterRow)"
            >
              <Pencil :size="12" />
              编辑
            </a-button>
          </template>
        </template>
      </a-table>
    </section>

    <a-drawer
      v-model:open="drawerOpen"
      :title="drawerTitle"
      width="min(460px, 100vw)"
      destroy-on-close
    >
      <a-alert
        v-if="drawerError"
        class="business-alert"
        type="error"
        show-icon
        :message="drawerError"
      />

      <a-form layout="vertical">
        <a-form-item v-if="activeTab === 'locations'" label="所属仓库" required>
          <a-select
            v-model:value="form.warehouseId"
            :options="warehouseOptions"
            placeholder="选择仓库"
          />
        </a-form-item>
        <a-form-item v-if="activeTab === 'skus'" label="所属商品" required>
          <a-select
            v-model:value="form.productId"
            show-search
            option-filter-prop="label"
            :options="productSelectOptions"
            placeholder="选择商品"
          />
        </a-form-item>
        <a-form-item :label="`${activeDefinition.label}编码`" required>
          <a-input
            v-model:value="form.code"
            class="mono"
            placeholder="由字母、数字或短横线组成"
          />
        </a-form-item>
        <a-form-item :label="`${activeDefinition.label}名称`" required>
          <a-input v-model:value="form.name" />
        </a-form-item>

        <template v-if="activeTab === 'skus'">
          <a-form-item label="规格">
            <a-input v-model:value="form.specification" placeholder="颜色、尺寸或包装规格" />
          </a-form-item>
          <a-form-item label="条码">
            <a-input v-model:value="form.barcode" class="mono" />
          </a-form-item>
          <a-form-item label="计量单位" required>
            <a-input v-model:value="form.unit" placeholder="件 / 箱 / 个" />
          </a-form-item>
        </template>

        <template v-if="activeTab === 'suppliers'">
          <a-form-item label="联系人">
            <a-input v-model:value="form.contactName" />
          </a-form-item>
          <a-form-item label="联系电话">
            <a-input v-model:value="form.phone" />
          </a-form-item>
        </template>

        <a-form-item label="状态">
          <a-select v-model:value="form.status" :options="statusOptions" />
        </a-form-item>
      </a-form>

      <div class="business-drawer-actions">
        <a-button @click="drawerOpen = false">取消</a-button>
        <a-button type="primary" :loading="saving" @click="save">
          {{ editingId ? '保存修改' : '创建' }}
        </a-button>
      </div>
    </a-drawer>
  </div>
</template>

<style scoped>
.master-tabs {
  padding: 0 16px;
}

.master-tabs :deep(.ant-tabs-nav) {
  margin-bottom: 0;
}
</style>
