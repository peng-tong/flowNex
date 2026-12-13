import { apiRequest } from '@/api/client'

export interface PageData<T> {
  items: T[]
  total: number
  page: number
  pageSize: number
}

export interface PageQuery {
  page: number
  pageSize: number
}

export type Status = 'ACTIVE' | 'INACTIVE'
export type PurchaseStatus =
  | 'DRAFT'
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'RECEIVING'
  | 'COMPLETED'
  | 'REJECTED'
  | 'CANCELLED'
export type OrderStatus =
  | 'PENDING_ALLOCATION'
  | 'ALLOCATED'
  | 'PICKING'
  | 'PICKED'
  | 'SHIPPED'
  | 'CANCELLED'
export type PickTaskStatus = 'PENDING' | 'PICKING' | 'PICKED' | 'CANCELLED'
export type ImportBatchStatus =
  | 'PENDING'
  | 'PROCESSING'
  | 'SUCCEEDED'
  | 'PARTIAL_FAILED'
  | 'FAILED'

export interface OptionItem {
  id: string
  code: string
  name: string
  detail: string | null
  warehouseId: string | null
}

export interface MasterDataOptions {
  warehouses: OptionItem[]
  locations: OptionItem[]
  skus: OptionItem[]
  suppliers: OptionItem[]
}

export interface Organization {
  id: string
  code: string
  name: string
  status: string
}

export interface Warehouse {
  id: string
  orgId: string
  code: string
  name: string
  status: Status
}

export interface Location {
  id: string
  warehouseId: string
  warehouseName: string
  code: string
  name: string
  status: Status
}

export interface Product {
  id: string
  code: string
  name: string
  status: Status
}

export interface Sku {
  id: string
  productId: string
  productName: string
  code: string
  name: string
  specification: string | null
  barcode: string | null
  unit: string
  status: Status
}

export interface Supplier {
  id: string
  code: string
  name: string
  contactName: string | null
  phone: string | null
  status: Status
}

export interface WarehousePayload {
  code: string
  name: string
  status: Status
}

export interface LocationPayload {
  warehouseId: string
  code: string
  name: string
  status: Status
}

export interface ProductPayload {
  code: string
  name: string
  status: Status
}

export interface SkuPayload {
  productId: string
  code: string
  name: string
  specification?: string
  barcode?: string
  unit: string
  status: Status
}

export interface SupplierPayload {
  code: string
  name: string
  contactName?: string
  phone?: string
  status: Status
}

function query<T extends object>(params: T): string {
  const search = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (
      (typeof value === 'string' || typeof value === 'number') &&
      value !== ''
    ) {
      search.set(key, String(value))
    }
  }
  return search.toString()
}

export const masterDataApi = {
  options(): Promise<MasterDataOptions> {
    return apiRequest<MasterDataOptions>('/master-data/options')
  },

  currentOrganization(): Promise<Organization> {
    return apiRequest<Organization>('/organizations/current')
  },

  warehouses(params: PageQuery & { keyword?: string; status?: string }) {
    return apiRequest<PageData<Warehouse>>(`/warehouses?${query(params)}`)
  },

  createWarehouse(payload: WarehousePayload) {
    return apiRequest<Warehouse>('/warehouses', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },

  updateWarehouse(id: string, payload: WarehousePayload) {
    return apiRequest<Warehouse>(`/warehouses/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    })
  },

  locations(
    params: PageQuery & {
      warehouseId?: string
      keyword?: string
      status?: string
    },
  ) {
    return apiRequest<PageData<Location>>(`/locations?${query(params)}`)
  },

  createLocation(payload: LocationPayload) {
    return apiRequest<Location>('/locations', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },

  updateLocation(id: string, payload: LocationPayload) {
    return apiRequest<Location>(`/locations/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    })
  },

  products(params: PageQuery & { keyword?: string; status?: string }) {
    return apiRequest<PageData<Product>>(`/products?${query(params)}`)
  },

  createProduct(payload: ProductPayload) {
    return apiRequest<Product>('/products', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },

  updateProduct(id: string, payload: ProductPayload) {
    return apiRequest<Product>(`/products/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    })
  },

  skus(
    params: PageQuery & {
      productId?: string
      keyword?: string
      status?: string
    },
  ) {
    return apiRequest<PageData<Sku>>(`/skus?${query(params)}`)
  },

  createSku(payload: SkuPayload) {
    return apiRequest<Sku>('/skus', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },

  updateSku(id: string, payload: SkuPayload) {
    return apiRequest<Sku>(`/skus/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    })
  },

  suppliers(params: PageQuery & { keyword?: string; status?: string }) {
    return apiRequest<PageData<Supplier>>(`/suppliers?${query(params)}`)
  },

  createSupplier(payload: SupplierPayload) {
    return apiRequest<Supplier>('/suppliers', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },

  updateSupplier(id: string, payload: SupplierPayload) {
    return apiRequest<Supplier>(`/suppliers/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    })
  },
}

export interface PurchaseOrderLine {
  id: string
  skuId: string
  skuCode: string
  skuName: string
  orderedQty: number
  receivedQty: number
  unitPrice: number
}

export interface PurchaseReceipt {
  id: string
  receiptNo: string
  receivedAt: string
  totalQty: number
}

export interface PurchaseOrderSummary {
  id: string
  orderNo: string
  supplierName: string
  warehouseName: string
  status: PurchaseStatus
  totalAmount: number
  lineCount: number
  createdAt: string
}

export interface PurchaseOrderDetail extends PurchaseOrderSummary {
  supplierId: string
  warehouseId: string
  rejectionReason: string | null
  submittedAt: string | null
  approvedAt: string | null
  lines: PurchaseOrderLine[]
  receipts: PurchaseReceipt[]
}

export interface PurchaseLinePayload {
  skuId: string
  orderedQty: number
  unitPrice: number
}

export interface PurchaseReceiptResult {
  receiptId: string
  receiptNo: string
  orderStatus: PurchaseStatus
  receivedNow: number
  totalReceived: number
  totalOrdered: number
}

export const procurementApi = {
  list(params: PageQuery & { keyword?: string; status?: string }) {
    return apiRequest<PageData<PurchaseOrderSummary>>(
      `/purchase-orders?${query(params)}`,
    )
  },

  detail(id: string) {
    return apiRequest<PurchaseOrderDetail>(`/purchase-orders/${id}`)
  },

  create(payload: {
    supplierId: string
    warehouseId: string
    lines: PurchaseLinePayload[]
  }) {
    return apiRequest<PurchaseOrderDetail>('/purchase-orders', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },

  submit(id: string) {
    return apiRequest<PurchaseOrderDetail>(`/purchase-orders/${id}/submit`, {
      method: 'POST',
    })
  },

  withdraw(id: string) {
    return apiRequest<PurchaseOrderDetail>(`/purchase-orders/${id}/withdraw`, {
      method: 'POST',
    })
  },

  approve(id: string) {
    return apiRequest<PurchaseOrderDetail>(`/purchase-orders/${id}/approve`, {
      method: 'POST',
    })
  },

  reject(id: string, reason: string) {
    return apiRequest<PurchaseOrderDetail>(`/purchase-orders/${id}/reject`, {
      method: 'POST',
      body: JSON.stringify({ reason }),
    })
  },

  cancel(id: string) {
    return apiRequest<PurchaseOrderDetail>(`/purchase-orders/${id}/cancel`, {
      method: 'POST',
    })
  },

  receive(
    id: string,
    lines: { purchaseOrderLineId: string; receivedQty: number; targetLocationId: string }[],
  ) {
    return apiRequest<PurchaseReceiptResult>(
      `/purchase-orders/${id}/receipts`,
      {
        method: 'POST',
        body: JSON.stringify({ lines }),
      },
    )
  },
}

export interface Stock {
  id: string
  skuId: string
  skuCode: string
  skuName: string
  warehouseId: string
  warehouseName: string
  locationId: string
  locationCode: string
  onHandQty: number
  allocatedQty: number
  availableQty: number
}

export interface Ledger {
  id: string
  ledgerType: string
  skuCode: string
  skuName: string
  warehouseName: string
  locationCode: string
  quantityDelta: number
  beforeOnHandQty: number
  afterOnHandQty: number
  sourceDocType: string
  sourceDocNo: string
  operatorName: string
  createdAt: string
}

export interface Adjustment {
  id: string
  adjustmentNo: string
  reason: string
  status: string
  lineCount: number
  createdAt: string
}

export const inventoryApi = {
  stocks(
    params: PageQuery & {
      skuId?: string
      warehouseId?: string
      locationId?: string
    },
  ) {
    return apiRequest<PageData<Stock>>(`/inventory/stocks?${query(params)}`)
  },

  ledger(
    params: PageQuery & {
      skuId?: string
      warehouseId?: string
      locationId?: string
      ledgerType?: string
    },
  ) {
    return apiRequest<PageData<Ledger>>(`/inventory/ledger?${query(params)}`)
  },

  adjustments(params: PageQuery) {
    return apiRequest<PageData<Adjustment>>(
      `/inventory/adjustments?${query(params)}`,
    )
  },

  createAdjustment(payload: {
    reason: string
    lines: {
      skuId: string
      warehouseId: string
      locationId: string
      adjustmentQty: number
    }[]
  }) {
    return apiRequest<Adjustment>('/inventory/adjustments', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },
}

export interface OrderLine {
  id: string
  skuId: string
  skuCode: string
  skuName: string
  orderedQty: number
  allocatedQty: number
  shippedQty: number
  unitPrice: number
}

export interface OrderAllocation {
  id: string
  orderLineId: string
  stockId: string
  skuCode: string
  skuName: string
  warehouseName: string
  locationCode: string
  allocatedQty: number
  pickedQty: number
  status: string
}

export interface OrderSummary {
  id: string
  orderNo: string
  channelCode: string
  externalOrderNo: string
  status: OrderStatus
  sourceType: string
  recipientName: string
  lineCount: number
  totalQty: number
  totalAmount: number
  createdAt: string
}

export interface OrderDetail extends OrderSummary {
  recipientPhone: string
  shippingAddress: string
  remark: string | null
  lines: OrderLine[]
  allocations: OrderAllocation[]
}

export interface OrderLinePayload {
  skuId: string
  orderedQty: number
  unitPrice: number
}

export interface OrderCreatePayload {
  channelCode: string
  externalOrderNo: string
  recipientName: string
  recipientPhone: string
  shippingAddress: string
  remark?: string
  lines: OrderLinePayload[]
}

export const orderApi = {
  list(
    params: PageQuery & {
      keyword?: string
      status?: string
      channelCode?: string
    },
  ) {
    return apiRequest<PageData<OrderSummary>>(`/orders?${query(params)}`)
  },

  detail(id: string) {
    return apiRequest<OrderDetail>(`/orders/${id}`)
  },

  create(payload: OrderCreatePayload) {
    return apiRequest<OrderDetail>('/orders', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },

  simulate(payload: Omit<OrderCreatePayload, 'channelCode' | 'externalOrderNo'>) {
    return apiRequest<OrderDetail>('/orders/simulate', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },

  allocate(id: string) {
    return apiRequest<OrderDetail>(`/orders/${id}/allocate`, {
      method: 'POST',
    })
  },

  cancel(id: string) {
    return apiRequest<OrderDetail>(`/orders/${id}/cancel`, {
      method: 'POST',
    })
  },
}

export interface ImportError {
  id: string
  lineNumber: number
  errorCode: string
  errorMessage: string
  maskedContent: string | null
}

export interface ImportBatch {
  id: string
  fileName: string
  status: ImportBatchStatus
  totalRows: number
  successRows: number
  failedRows: number
  errorSummary: string | null
  createdAt: string
}

export interface ImportBatchDetail {
  batch: ImportBatch
  errors: ImportError[]
}

export const orderImportApi = {
  list(params: PageQuery & { status?: string }) {
    return apiRequest<PageData<ImportBatch>>(
      `/orders/imports?${query(params)}`,
    )
  },

  detail(id: string) {
    return apiRequest<ImportBatchDetail>(`/orders/imports/${id}`)
  },

  upload(file: File) {
    const body = new FormData()
    body.append('file', file)
    return apiRequest<ImportBatch>('/orders/imports', {
      method: 'POST',
      body,
    })
  },
}

export interface PickTask {
  id: string
  taskNo: string
  orderId: string
  orderNo: string
  orderLineId: string
  skuCode: string
  skuName: string
  warehouseName: string
  locationCode: string
  expectedQty: number
  pickedQty: number
  status: PickTaskStatus
  createdAt: string
}

export interface Shipment {
  id: string
  shipmentNo: string
  orderId: string
  orderNo: string
  carrier: string
  trackingNo: string
  shippedBy: string
  shippedAt: string
}

export const fulfillmentApi = {
  pickTasks(params: PageQuery & { keyword?: string; status?: string }) {
    return apiRequest<PageData<PickTask>>(`/pick-tasks?${query(params)}`)
  },

  startTask(id: string) {
    return apiRequest<PickTask>(`/pick-tasks/${id}/start`, { method: 'POST' })
  },

  completeTask(id: string, pickedQty: number) {
    return apiRequest<PickTask>(`/pick-tasks/${id}/complete`, {
      method: 'POST',
      body: JSON.stringify({ pickedQty }),
    })
  },

  ship(orderId: string, payload: { carrier: string; trackingNo: string }) {
    return apiRequest<Shipment>(`/orders/${orderId}/ship`, {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },

  shipments(params: PageQuery) {
    return apiRequest<PageData<Shipment>>(`/shipments?${query(params)}`)
  },
}
