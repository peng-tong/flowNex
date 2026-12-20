const DATA = window.FLOWNEX_DATA
const app = document.querySelector("#app")
const overlayRoot = document.querySelector("#overlay-root")
const toast = document.querySelector("#toast")

const routeMeta = {
  dashboard: { title: "运营工作台", section: "运营" },
  "master-data": { title: "主数据", section: "基础资料" },
  procurement: { title: "采购管理", section: "业务链路" },
  inventory: { title: "库存管理", section: "业务链路" },
  orders: { title: "订单管理", section: "业务链路" },
  fulfillment: { title: "履约管理", section: "业务链路" },
  system: { title: "用户与角色", section: "系统管理" },
  audit: { title: "操作日志", section: "系统管理" },
  roles: { title: "角色与权限", section: "系统管理" },
  login: { title: "登录", section: "账户" },
}

const navGroups = [
  {
    label: "运营",
    items: [{ route: "dashboard", label: "工作台", icon: "layout-dashboard" }],
  },
  {
    label: "基础资料",
    items: [{ route: "master-data", label: "主数据", icon: "boxes" }],
  },
  {
    label: "业务链路",
    items: [
      { route: "procurement", label: "采购管理", icon: "shopping-cart" },
      { route: "inventory", label: "库存管理", icon: "warehouse" },
      { route: "orders", label: "订单管理", icon: "clipboard-list" },
      { route: "fulfillment", label: "履约管理", icon: "truck" },
    ],
  },
  {
    label: "系统管理",
    items: [
      { route: "system", label: "用户与角色", icon: "users" },
      { route: "audit", label: "操作日志", icon: "scroll-text" },
      { route: "roles", label: "角色与权限", icon: "key-round" },
    ],
  },
]

const masterTabDefs = [
  { key: "warehouses", label: "仓库", icon: "warehouse" },
  { key: "locations", label: "库位", icon: "map-pin" },
  { key: "products", label: "商品", icon: "package" },
  { key: "skus", label: "SKU", icon: "barcode" },
  { key: "suppliers", label: "供应商", icon: "truck" },
]

const purchaseStatuses = {
  DRAFT: ["草稿", "neutral"],
  PENDING_APPROVAL: ["待审核", "blue"],
  APPROVED: ["已审核", "cyan"],
  RECEIVING: ["收货中", "orange"],
  COMPLETED: ["已完成", "green"],
  REJECTED: ["已驳回", "red"],
  CANCELLED: ["已取消", "neutral"],
}

const orderStatuses = {
  PENDING_ALLOCATION: ["待分配", "neutral"],
  ALLOCATED: ["已分配", "cyan"],
  PICKING: ["拣货中", "blue"],
  PICKED: ["已拣货", "orange"],
  SHIPPED: ["已发货", "green"],
  CANCELLED: ["已取消", "neutral"],
}

const taskStatuses = {
  PENDING: ["待拣货", "neutral"],
  PICKING: ["拣货中", "blue"],
  PICKED: ["已拣货", "green"],
  CANCELLED: ["已取消", "neutral"],
}

const importStatuses = {
  PENDING: ["排队中", "neutral"],
  PROCESSING: ["处理中", "blue"],
  SUCCEEDED: ["全部成功", "green"],
  PARTIAL_FAILED: ["部分失败", "orange"],
  FAILED: ["处理失败", "red"],
}

const ledgerTypes = {
  PURCHASE_RECEIPT: ["采购入库", "green"],
  ORDER_SHIPMENT: ["订单发货", "blue"],
  ADJUSTMENT: ["库存调整", "orange"],
}

const state = {
  route: parseRoute(),
  sidebarCollapsed: safeStorageGet("flownex.canvas.sidebar") === "collapsed",
  mobileMenuOpen: false,
  userMenuOpen: false,
  tabs: {
    master: "warehouses",
    inventory: "stocks",
    orders: "orders",
    fulfillment: "picking",
    rbac: "roles",
  },
  filters: {
    master: { keyword: "", status: "", warehouseId: "", productId: "" },
    procurement: { keyword: "", status: "" },
    inventory: { sku: "", warehouse: "", location: "", type: "" },
    orders: { keyword: "", status: "" },
    imports: { status: "" },
    fulfillment: { keyword: "", status: "PENDING" },
    users: { keyword: "", status: "" },
    audit: { keyword: "", resource: "", result: "", from: "", to: "" },
  },
  rbac: {
    role: "ADMIN",
    granted: new Set(DATA.resources.filter((item) => item.granted).map((item) => item.code)),
  },
}

function parseRoute() {
  const value = window.location.hash.replace(/^#\/?/, "")
  return routeMeta[value] ? value : "dashboard"
}

function safeStorageGet(key) {
  try {
    return window.localStorage.getItem(key)
  } catch {
    return null
  }
}

function safeStorageSet(key, value) {
  try {
    window.localStorage.setItem(key, value)
  } catch {
    // Local storage can be unavailable in embedded preview contexts.
  }
}

function escapeHtml(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
}

function formatMoney(value) {
  return `¥${Number(value || 0).toLocaleString("zh-CN", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })}`
}

function todayLabel() {
  return new Intl.DateTimeFormat("zh-CN", {
    year: "numeric",
    month: "long",
    day: "numeric",
    weekday: "long",
  }).format(new Date())
}

function renderIcons() {
  if (window.lucide) {
    window.lucide.createIcons({ attrs: { "stroke-width": 1.8 } })
  }
}

function showToast(message) {
  toast.textContent = message
  toast.classList.add("is-visible")
  window.clearTimeout(showToast.timer)
  showToast.timer = window.setTimeout(() => toast.classList.remove("is-visible"), 2200)
}

function icon(name, size = 16) {
  return `<i data-lucide="${name}" style="--icon-size:${size}px"></i>`
}

function tag(label, tone = "neutral") {
  return `<span class="tag tag--${tone}"><i></i>${escapeHtml(label)}</span>`
}

function statusTag(status, map) {
  const meta = map[status] || [status, "neutral"]
  return tag(meta[0], meta[1])
}

function pageHeader({ kicker, iconName, title, subtitle, actions = "" }) {
  return `
    <header class="page-head">
      <div class="page-head-copy">
        <p class="page-kicker">${iconName ? icon(iconName, 14) : ""}${escapeHtml(kicker)}</p>
        <h1>${escapeHtml(title)}</h1>
        <p class="page-subtitle">${escapeHtml(subtitle)}</p>
      </div>
      ${actions ? `<div class="page-actions">${actions}</div>` : ""}
    </header>`
}

function button(label, action, options = {}) {
  const {
    tone = "secondary",
    iconName = "",
    id = "",
    disabled = false,
    attrs = "",
    type = "button",
  } = options
  return `<button class="btn btn--${tone}" type="${type}" ${action ? `data-action="${action}"` : ""} ${id ? `data-id="${id}"` : ""} ${disabled ? "disabled" : ""} ${attrs}>${iconName ? icon(iconName, 14) : ""}<span>${label}</span></button>`
}

function tabButton(label, active, attrs, count = null) {
  return `<button class="tab ${active ? "is-active" : ""}" type="button" ${attrs}>${escapeHtml(label)}${count === null ? "" : `<b>${count}</b>`}</button>`
}

function renderTable(columns, rows, options = {}) {
  const { minWidth = 800, empty = "没有符合条件的数据", rowClass = () => "" } = options
  return `
    <div class="table-wrap">
      <table class="data-table" style="--table-min:${minWidth}px">
        <thead><tr>${columns.map((column) => `<th class="${column.align ? `is-${column.align}` : ""}">${escapeHtml(column.label)}</th>`).join("")}</tr></thead>
        <tbody>
          ${
            rows.length
              ? rows
                  .map(
                    (row) =>
                      `<tr class="${rowClass(row)}">${columns
                        .map(
                          (column) =>
                            `<td class="${column.align ? `is-${column.align}` : ""}">${column.cell(row)}</td>`,
                        )
                        .join("")}</tr>`,
                  )
                  .join("")
              : `<tr class="empty-row"><td colspan="${columns.length}"><div class="empty-state">${icon("search-x", 21)}<strong>${escapeHtml(empty)}</strong><span>调整关键词或筛选条件后重试。</span></div></td></tr>`
          }
        </tbody>
      </table>
    </div>`
}

function pagination(total, noun = "条") {
  return `
    <footer class="pagination">
      <span>共 ${total} ${noun}</span>
      <div><select aria-label="每页条数"><option>20 条 / 页</option><option>50 条 / 页</option><option>100 条 / 页</option></select><button class="is-current" type="button">1</button><button type="button" disabled>${icon("chevron-right", 12)}</button></div>
    </footer>`
}

function searchField(scope, value, placeholder) {
  return `<label class="search-field">${icon("search", 14)}<input type="search" data-filter="${scope}.keyword" value="${escapeHtml(value)}" placeholder="${escapeHtml(placeholder)}" /></label>`
}

function selectField(label, scope, key, value, options, wide = false) {
  return `
    <label class="select-field ${wide ? "is-wide" : ""}">
      ${label ? `<span>${escapeHtml(label)}</span>` : ""}
      <select data-filter="${scope}.${key}">
        ${options
          .map(
            (option) =>
              `<option value="${escapeHtml(option.value)}" ${String(option.value) === String(value) ? "selected" : ""}>${escapeHtml(option.label)}</option>`,
          )
          .join("")}
      </select>
    </label>`
}

function toolbar(inner, scope, options = {}) {
  const { showRefresh = true, refreshAction = `${scope}-refresh` } = options
  return `<div class="toolbar"><div class="toolbar-filters">${inner}</div>${showRefresh ? `<button class="icon-button" type="button" data-action="${refreshAction}" title="刷新列表" aria-label="刷新列表">${icon("refresh-cw", 15)}</button>` : ""}</div>`
}

function queryActions(scope) {
  return `${button("查询", `${scope}-query`, { tone: "primary" })}${button("重置", `${scope}-reset`)}`
}

function sidebarMarkup() {
  const session = DATA.session
  return `
    <aside class="sidebar ${state.sidebarCollapsed ? "is-collapsed" : ""}" aria-label="主导航">
      <div class="sidebar-head">
        <a class="brand" href="#dashboard" aria-label="FlowNex 首页">
          <span class="brand-mark">F</span>
          <span class="brand-copy"><strong>FlowNex</strong><small>运营中台</small></span>
        </a>
        <button class="sidebar-toggle" type="button" data-action="toggle-sidebar" aria-label="${state.sidebarCollapsed ? "展开菜单" : "收起菜单"}" title="${state.sidebarCollapsed ? "展开菜单" : "收起菜单"}">${icon(state.sidebarCollapsed ? "panel-left-open" : "panel-left-close", 17)}</button>
      </div>
      <div class="workspace-chip">
        <span class="workspace-dot"></span>
        <div><strong>单组织运营</strong><small>FlowNex 工作空间</small></div>
      </div>
      <nav class="sidebar-nav">
        ${navGroups
          .map(
            (group) => `
              <section class="nav-group">
                <p class="nav-group-label">${escapeHtml(group.label)}</p>
                ${group.items
                  .map(
                    (item) => `
                      <a class="nav-item ${state.route === item.route ? "is-active" : ""}" href="#${item.route}" title="${escapeHtml(item.label)}">
                        ${icon(item.icon, 18)}
                        <span>${escapeHtml(item.label)}</span>
                      </a>`,
                  )
                  .join("")}
              </section>`,
          )
          .join("")}
      </nav>
      <div class="sidebar-foot">
        <div class="environment-row">
          <span class="environment-dot"></span>
          <div><strong>Docker 环境</strong><small>localhost</small></div>
        </div>
        <span class="version">v0.1.0</span>
      </div>
      <div class="sidebar-profile">
        <span class="avatar">${session.initials}</span>
        <div><strong>${session.displayName}</strong><small>${session.role}</small></div>
      </div>
    </aside>
    <button class="mobile-backdrop ${state.mobileMenuOpen ? "is-visible" : ""}" type="button" data-action="close-mobile" aria-label="关闭菜单"></button>`
}

function topbarMarkup() {
  const meta = routeMeta[state.route]
  return `
    <header class="topbar">
      <div class="topbar-left">
        <button class="mobile-menu-button" type="button" data-action="toggle-mobile" aria-label="打开菜单">${icon("menu", 19)}</button>
        <div class="breadcrumb-copy"><span>${escapeHtml(meta.section)}</span><strong>${escapeHtml(meta.title)}</strong></div>
      </div>
      <label class="global-search">${icon("search", 15)}<input type="search" placeholder="搜索订单、SKU、供应商" /><kbd>⌘ K</kbd></label>
      <div class="topbar-right">
        <span class="system-chip"><i></i>全部系统正常</span>
        <button class="icon-button notification-button" type="button" aria-label="通知">${icon("bell", 17)}<span></span></button>
        <div class="user-anchor">
          <button class="user-button" type="button" data-action="toggle-user-menu" aria-expanded="${state.userMenuOpen}">
            <span class="avatar">${DATA.session.initials}</span>
            <span><strong>${DATA.session.displayName}</strong><small>${DATA.session.role}</small></span>
            ${icon("chevron-down", 13)}
          </button>
          ${
            state.userMenuOpen
              ? `<div class="user-popover">
                  <div class="user-popover-head"><strong>${DATA.session.displayName}</strong><span>${DATA.session.username} · ${DATA.session.role}</span></div>
                  <button type="button" data-go="roles">${icon("key-round", 14)}账户与权限</button>
                  <button type="button" data-action="logout">${icon("log-out", 14)}退出登录</button>
                </div>`
              : ""
          }
        </div>
      </div>
    </header>`
}

function renderShell() {
  return `
    <div class="app-shell ${state.sidebarCollapsed ? "sidebar-is-collapsed" : ""} ${state.mobileMenuOpen ? "mobile-menu-is-open" : ""}">
      ${sidebarMarkup()}
      <section class="app-frame">
        ${topbarMarkup()}
        <main class="app-main">${renderView()}</main>
      </section>
    </div>`
}

function renderLogin() {
  return `
    <main class="login-page">
      <section class="login-story">
        <div class="login-brand">${icon("orbit", 23)}<div><strong>FlowNex</strong><small>运营中台</small></div></div>
        <div class="login-story-copy">
          <p>ERP · WMS · OMS</p>
          <h1>把采购、库存与订单履约放进同一条业务链。</h1>
          <span>FlowNex 面向单组织、单仓运营，当前已接入身份认证与基础设施监控。</span>
        </div>
        <div class="login-process">
          <div><span>${icon("shopping-cart", 18)}</span><section><strong>采购入库</strong><small>供应商、收货、上架</small></section><b>01</b></div>
          <i></i>
          <div><span>${icon("boxes", 18)}</span><section><strong>库存分配</strong><small>库位、占用、可用量</small></section><b>02</b></div>
          <i></i>
          <div><span>${icon("package-check", 18)}</span><section><strong>订单履约</strong><small>拣货、复核、发货</small></section><b>03</b></div>
        </div>
        <footer><span>FLOWNEX OPERATIONS CONSOLE</span><span>v0.1.0</span></footer>
      </section>
      <section class="login-panel">
        <div class="login-form-wrap">
          <p class="page-kicker">${icon("user-round", 14)}运营中台</p>
          <h2>登录 FlowNex</h2>
          <p class="login-subtitle">使用系统账号进入运营工作台。</p>
          <form class="login-form" data-form="login">
            <label class="field"><span>账号</span><div class="input-with-icon">${icon("user-round", 15)}<input name="username" value="admin" autocomplete="username" /></div></label>
            <label class="field"><span>密码</span><div class="input-with-icon">${icon("lock-keyhole", 15)}<input name="password" type="password" placeholder="请输入密码" autocomplete="current-password" /></div></label>
            <button class="btn btn--primary login-submit" type="submit">进入工作台 ${icon("arrow-right", 16)}</button>
          </form>
          <div class="demo-account">
            <div><span>本地默认账号</span><code>admin / flownex_dev_admin</code></div>
            <button type="button" data-action="fill-demo">填入</button>
          </div>
          <p class="security-note">密码仅以 BCrypt 哈希存储，部署到共享环境前请覆盖默认密码。</p>
        </div>
      </section>
    </main>`
}

function renderView() {
  const views = {
    dashboard: renderDashboard,
    "master-data": renderMasterData,
    procurement: renderProcurement,
    inventory: renderInventory,
    orders: renderOrders,
    fulfillment: renderFulfillment,
    system: renderUsers,
    audit: renderAudit,
    roles: renderRbac,
  }
  return (views[state.route] || renderDashboard)()
}

function renderDashboard() {
  const columns = [
    {
      label: "业务模块",
      cell: (row) => `<div class="module-cell">${icon(row.icon, 16)}<strong>${escapeHtml(row.module)}</strong></div>`,
    },
    { label: "当前范围", cell: (row) => escapeHtml(row.scope) },
    { label: "接入状态", cell: (row) => tag(row.status, "green") },
    {
      label: "",
      align: "right",
      cell: (row) => `<button class="table-link" type="button" data-go="${row.route}">查看</button>`,
    },
  ]
  return `
    ${pageHeader({
      kicker: "运营总览",
      iconName: "layout-dashboard",
      title: "运营工作台",
      subtitle: `${todayLabel()} · 单组织 · 单仓模式`,
      actions: `<span class="environment-label"><i></i>Docker 本地环境</span>${button("刷新状态", "refresh-dashboard", { iconName: "refresh-cw" })}`,
    })}
    <section class="summary-band">
      <article><span class="summary-icon mint">${icon("activity", 18)}</span><div><small>系统状态</small><strong>全部正常</strong></div><b>12:48:06</b></article>
      <article><span class="summary-icon blue">${icon("shield-check", 18)}</span><div><small>当前身份</small><strong>${DATA.session.displayName}</strong></div><b>${DATA.session.role}</b></article>
      <article><span class="summary-icon orange">${icon("clock-3", 18)}</span><div><small>API 响应</small><strong>32 ms</strong></div><b>实时请求</b></article>
      <article><span class="summary-icon violet">${icon("layers-3", 18)}</span><div><small>业务边界</small><strong>单仓闭环</strong></div><b>首版范围</b></article>
    </section>
    <section class="dashboard-grid">
      <article class="panel dashboard-modules">
        <header class="panel-head"><div><h2>业务模块</h2><p>当前代码实现进度与后续业务入口</p></div><span class="count-chip">06</span></header>
        ${renderTable(columns, DATA.dashboardModules, { minWidth: 680 })}
      </article>
      <aside class="panel infrastructure-panel">
        <header class="panel-head"><div><h2>基础设施</h2><p>容器内实时连通检查</p></div><span class="health-mark">${icon("circle-check", 18)}</span></header>
        <div class="component-list">
          ${DATA.systemComponents
            .map(
              (item) => `<div class="component-row"><span>${icon(item.icon, 15)}</span><strong>${item.label}</strong><b class="is-up">${item.state}</b></div>`,
            )
            .join("")}
        </div>
        <footer class="component-foot"><span>检查时间</span><strong>12:48:06</strong></footer>
      </aside>
    </section>`
}

function masterRows() {
  const { tab } = { tab: state.tabs.master }
  const filter = state.filters.master
  const keyword = filter.keyword.trim().toLowerCase()
  return DATA.master[tab].filter((row) => {
    if (filter.status && row.status !== filter.status) return false
    if (tab === "locations" && filter.warehouseId && row.warehouseId !== filter.warehouseId) return false
    if (tab === "skus" && filter.productId && row.productId !== filter.productId) return false
    if (!keyword) return true
    return [row.code, row.name, row.warehouseName, row.productName, row.specification, row.barcode, row.contactName, row.phone]
      .filter(Boolean)
      .some((value) => String(value).toLowerCase().includes(keyword))
  })
}

function masterColumns() {
  const tab = state.tabs.master
  const edit = (row) => `<button class="table-link" type="button" data-action="master-edit" data-id="${row.id}">编辑</button>`
  if (tab === "warehouses") {
    return [
      { label: "仓库编码", cell: (row) => `<code>${escapeHtml(row.code)}</code>` },
      { label: "仓库名称", cell: (row) => `<strong>${escapeHtml(row.name)}</strong>` },
      { label: "状态", cell: (row) => tag(row.status === "ACTIVE" ? "启用" : "停用", row.status === "ACTIVE" ? "green" : "neutral") },
      { label: "", align: "right", cell: edit },
    ]
  }
  if (tab === "locations") {
    return [
      { label: "仓库", cell: (row) => escapeHtml(row.warehouseName) },
      { label: "库位编码", cell: (row) => `<code>${escapeHtml(row.code)}</code>` },
      { label: "库位名称", cell: (row) => `<strong>${escapeHtml(row.name)}</strong>` },
      { label: "状态", cell: (row) => tag(row.status === "ACTIVE" ? "启用" : "停用", row.status === "ACTIVE" ? "green" : "neutral") },
      { label: "", align: "right", cell: edit },
    ]
  }
  if (tab === "products") {
    return [
      { label: "商品编码", cell: (row) => `<code>${escapeHtml(row.code)}</code>` },
      { label: "商品名称", cell: (row) => `<strong>${escapeHtml(row.name)}</strong>` },
      { label: "状态", cell: (row) => tag(row.status === "ACTIVE" ? "启用" : "停用", row.status === "ACTIVE" ? "green" : "neutral") },
      { label: "", align: "right", cell: edit },
    ]
  }
  if (tab === "skus") {
    return [
      { label: "SKU", cell: (row) => `<div class="cell-stack"><strong>${escapeHtml(row.code)} · ${escapeHtml(row.name)}</strong><span>${escapeHtml(row.barcode || "无条码")}</span></div>` },
      { label: "所属商品", cell: (row) => escapeHtml(row.productName) },
      { label: "规格", cell: (row) => escapeHtml(row.specification || "—") },
      { label: "条码", cell: (row) => `<code>${escapeHtml(row.barcode || "—")}</code>` },
      { label: "单位", cell: (row) => escapeHtml(row.unit) },
      { label: "状态", cell: (row) => tag(row.status === "ACTIVE" ? "启用" : "停用", row.status === "ACTIVE" ? "green" : "neutral") },
      { label: "", align: "right", cell: edit },
    ]
  }
  return [
    { label: "供应商", cell: (row) => `<div class="cell-stack"><strong>${escapeHtml(row.name)}</strong><span>${escapeHtml(row.code)}</span></div>` },
    { label: "联系人", cell: (row) => escapeHtml(row.contactName || "—") },
    { label: "联系电话", cell: (row) => `<code>${escapeHtml(row.phone || "—")}</code>` },
    { label: "状态", cell: (row) => tag(row.status === "ACTIVE" ? "启用" : "停用", row.status === "ACTIVE" ? "green" : "neutral") },
    { label: "", align: "right", cell: edit },
  ]
}

function masterFilterMarkup() {
  const tab = state.tabs.master
  const filter = state.filters.master
  const label = masterTabDefs.find((item) => item.key === tab).label
  let context = ""
  if (tab === "locations") {
    context = selectField("仓库", "master", "warehouseId", filter.warehouseId, [
      { label: "全部仓库", value: "" },
      ...DATA.master.warehouses.map((row) => ({ label: `${row.code} · ${row.name}`, value: row.id })),
    ], true)
  }
  if (tab === "skus") {
    context = selectField("商品", "master", "productId", filter.productId, [
      { label: "全部商品", value: "" },
      ...DATA.master.products.map((row) => ({ label: `${row.code} · ${row.name}`, value: row.id })),
    ], true)
  }
  return `${searchField("master", filter.keyword, `搜索${label}编码或名称`)}${context}${selectField("状态", "master", "status", filter.status, [
    { label: "全部状态", value: "" },
    { label: "启用", value: "ACTIVE" },
    { label: "停用", value: "INACTIVE" },
  ])}${queryActions("master")}`
}

function renderMasterData() {
  const active = state.tabs.master
  const label = masterTabDefs.find((item) => item.key === active).label
  const rows = masterRows()
  return `
    ${pageHeader({
      kicker: "基础资料",
      iconName: "boxes",
      title: "主数据",
      subtitle: "维护仓库、库位、商品、SKU 与供应商，所有业务单据从这里取用启用数据。",
      actions: button(`新建${label}`, "master-create", { tone: "primary", iconName: "plus" }),
    })}
    <section class="surface">
      <div class="tabs">
        ${masterTabDefs
          .map((tab) =>
            tabButton(
              tab.label,
              active === tab.key,
              `data-page-tab="master" data-value="${tab.key}"`,
              DATA.master[tab.key].length,
            ),
          )
          .join("")}
      </div>
      ${toolbar(masterFilterMarkup(), "master")}
      ${renderTable(masterColumns(), rows, { minWidth: active === "skus" ? 1040 : 760, empty: `没有匹配的${label}数据` })}
      ${pagination(rows.length)}
    </section>`
}

function procurementRows() {
  const filter = state.filters.procurement
  const keyword = filter.keyword.trim().toLowerCase()
  return DATA.procurement.filter((row) => {
    if (filter.status && row.status !== filter.status) return false
    if (!keyword) return true
    return [row.orderNo, row.supplierName, row.warehouseName].some((value) =>
      String(value).toLowerCase().includes(keyword),
    )
  })
}

function renderProcurement() {
  const filter = state.filters.procurement
  const rows = procurementRows()
  const columns = [
    { label: "采购单", cell: (row) => `<div class="cell-stack"><strong>${escapeHtml(row.orderNo)}</strong><span>创建人：林雅</span></div>` },
    { label: "供应商", cell: (row) => escapeHtml(row.supplierName) },
    { label: "收货仓库", cell: (row) => escapeHtml(row.warehouseName) },
    { label: "状态", cell: (row) => statusTag(row.status, purchaseStatuses) },
    { label: "金额", align: "right", cell: (row) => `<strong class="money">${formatMoney(row.amount)}</strong>` },
    { label: "创建时间", cell: (row) => `<span class="muted-text">${escapeHtml(row.createdAt)}</span>` },
    {
      label: "",
      align: "right",
      cell: (row) => {
        const actions = [`<button class="table-link" type="button" data-action="procurement-view" data-id="${row.id}">查看</button>`]
        if (row.status === "DRAFT") actions.push(`<button class="table-link" type="button" data-action="purchase-submit" data-id="${row.id}">提交审核</button>`)
        if (row.status === "PENDING_APPROVAL") actions.push(`<button class="table-link" type="button" data-action="purchase-approve" data-id="${row.id}">审核通过</button>`)
        if (["APPROVED", "RECEIVING"].includes(row.status)) actions.push(`<button class="table-link" type="button" data-action="purchase-receive" data-id="${row.id}">收货</button>`)
        if (["DRAFT", "APPROVED"].includes(row.status)) actions.push(`<button class="table-link is-danger" type="button" data-action="purchase-cancel" data-id="${row.id}">取消</button>`)
        return `<div class="table-actions">${actions.join("")}</div>`
      },
    },
  ]
  return `
    ${pageHeader({
      kicker: "Procurement",
      iconName: "shopping-cart",
      title: "采购管理",
      subtitle: "从采购申请到审核、分批收货和库位上架，形成可追溯的入库链路。",
      actions: button("新建采购单", "procurement-create", { tone: "primary", iconName: "plus" }),
    })}
    <section class="surface">
      ${toolbar(
        `${searchField("procurement", filter.keyword, "搜索采购单号、供应商")}${selectField("状态", "procurement", "status", filter.status, [
          { label: "全部状态", value: "" },
          ...Object.entries(purchaseStatuses).map(([value, meta]) => ({ label: meta[0], value })),
        ])}${queryActions("procurement")}`,
        "procurement",
      )}
      ${renderTable(columns, rows, { minWidth: 1050, empty: "没有匹配的采购单" })}
      ${pagination(rows.length, "张采购单")}
    </section>`
}

function inventoryRows() {
  const tab = state.tabs.inventory
  const filter = state.filters.inventory
  if (tab === "adjustments") return DATA.inventory.adjustments
  return DATA.inventory[tab].filter((row) => {
    if (filter.sku && !`${row.skuCode} ${row.skuName}`.toLowerCase().includes(filter.sku.toLowerCase())) return false
    if (filter.warehouse && row.warehouseName !== filter.warehouse) return false
    if (filter.location && row.locationCode !== filter.location) return false
    if (tab === "ledger" && filter.type && row.ledgerType !== filter.type) return false
    return true
  })
}

function inventoryColumns() {
  const tab = state.tabs.inventory
  if (tab === "stocks") {
    return [
      { label: "SKU", cell: (row) => `<div class="cell-stack"><strong>${escapeHtml(row.skuCode)} · ${escapeHtml(row.skuName)}</strong></div>` },
      { label: "仓库", cell: (row) => escapeHtml(row.warehouseName) },
      { label: "库位", cell: (row) => `<code>${escapeHtml(row.locationCode)}</code>` },
      { label: "在库", align: "right", cell: (row) => `<strong>${row.onHandQty}</strong>` },
      { label: "占用", align: "right", cell: (row) => row.allocatedQty },
      { label: "可用", align: "right", cell: (row) => `<strong class="available-number">${row.availableQty}</strong>` },
    ]
  }
  if (tab === "ledger") {
    return [
      { label: "类型", cell: (row) => statusTag(row.ledgerType, ledgerTypes) },
      { label: "SKU", cell: (row) => `<div class="cell-stack"><strong>${escapeHtml(row.skuCode)} · ${escapeHtml(row.skuName)}</strong></div>` },
      { label: "库位", cell: (row) => `<code>${escapeHtml(row.locationCode)}</code>` },
      { label: "变动", align: "right", cell: (row) => `<strong class="${row.quantityDelta > 0 ? "delta-up" : "delta-down"}">${row.quantityDelta > 0 ? "+" : ""}${row.quantityDelta}</strong>` },
      { label: "库存前后", align: "right", cell: (row) => `<code>${row.beforeOnHandQty} → ${row.afterOnHandQty}</code>` },
      { label: "来源单据", cell: (row) => `<div class="cell-stack"><strong>${escapeHtml(row.sourceDocNo)}</strong><span>${escapeHtml(row.sourceDocType)} · ${escapeHtml(row.operatorName)}</span></div>` },
      { label: "操作时间", cell: (row) => `<span class="muted-text">${escapeHtml(row.createdAt)}</span>` },
    ]
  }
  return [
    { label: "调整单号", cell: (row) => `<div class="cell-stack"><strong>${escapeHtml(row.adjustmentNo)}</strong><span>${escapeHtml(row.status)}</span></div>` },
    { label: "调整原因", cell: (row) => escapeHtml(row.reason) },
    { label: "明细数", align: "right", cell: (row) => row.lineCount },
    { label: "状态", cell: () => tag("已过账", "green") },
    { label: "创建时间", cell: (row) => `<span class="muted-text">${escapeHtml(row.createdAt)}</span>` },
  ]
}

function inventoryToolbar() {
  const filter = state.filters.inventory
  if (state.tabs.inventory === "adjustments") {
    return toolbar(`<span class="toolbar-note">${icon("lock-keyhole", 14)}库存调整记录不可修改或删除</span>`, "inventory")
  }
  const skuOptions = [
    { label: "全部 SKU", value: "" },
    ...DATA.master.skus.map((row) => ({ label: `${row.code} · ${row.name}`, value: row.code })),
  ]
  const warehouseOptions = [
    { label: "全部仓库", value: "" },
    ...DATA.master.warehouses.filter((row) => row.status === "ACTIVE").map((row) => ({ label: row.name, value: row.name })),
  ]
  const locationOptions = [
    { label: "全部库位", value: "" },
    ...DATA.master.locations.filter((row) => row.status === "ACTIVE").map((row) => ({ label: row.code, value: row.code })),
  ]
  const typeFilter =
    state.tabs.inventory === "ledger"
      ? selectField("类型", "inventory", "type", filter.type, [
          { label: "全部类型", value: "" },
          ...Object.entries(ledgerTypes).map(([value, meta]) => ({ label: meta[0], value })),
        ])
      : ""
  return toolbar(
    `${selectField("", "inventory", "sku", filter.sku, skuOptions, true)}${selectField("", "inventory", "warehouse", filter.warehouse, warehouseOptions)}${selectField("", "inventory", "location", filter.location, locationOptions)}${typeFilter}${queryActions("inventory")}`,
    "inventory",
  )
}

function renderInventory() {
  const tab = state.tabs.inventory
  const rows = inventoryRows()
  return `
    ${pageHeader({
      kicker: "Inventory",
      iconName: "warehouse",
      title: "库存管理",
      subtitle: "查看库位实时库存、占用数量与完整流水；调整必须填写原因并立即过账。",
      actions: button("库存调整", "inventory-adjust", { tone: "primary", iconName: "sliders-horizontal" }),
    })}
    <section class="surface">
      <div class="tabs">
        ${tabButton("库位库存", tab === "stocks", 'data-page-tab="inventory" data-value="stocks"', DATA.inventory.stocks.length)}
        ${tabButton("库存流水", tab === "ledger", 'data-page-tab="inventory" data-value="ledger"', DATA.inventory.ledger.length)}
        ${tabButton("调整记录", tab === "adjustments", 'data-page-tab="inventory" data-value="adjustments"', DATA.inventory.adjustments.length)}
      </div>
      ${inventoryToolbar()}
      ${renderTable(inventoryColumns(), rows, { minWidth: tab === "ledger" ? 1080 : 760, empty: "没有匹配的库存记录" })}
      ${pagination(rows.length)}
    </section>`
}

function orderRows() {
  const filter = state.filters.orders
  const keyword = filter.keyword.trim().toLowerCase()
  return DATA.orders.orders.filter((row) => {
    if (filter.status && row.status !== filter.status) return false
    if (!keyword) return true
    return [row.orderNo, row.externalOrderNo, row.recipientName].some((value) =>
      String(value).toLowerCase().includes(keyword),
    )
  })
}

function renderOrders() {
  const tab = state.tabs.orders
  const filter = state.filters.orders
  const importFilter = state.filters.imports
  const actions =
    tab === "orders"
      ? `${button("模拟订单", "order-simulate", { iconName: "sparkles" })}${button("手工建单", "order-manual", { tone: "primary", iconName: "plus" })}`
      : button("上传 CSV", "import-upload", { tone: "primary", iconName: "upload" })
  let body = ""
  if (tab === "orders") {
    const columns = [
      { label: "订单", cell: (row) => `<div class="cell-stack"><strong>${escapeHtml(row.orderNo)}</strong><span>${escapeHtml(row.channelCode)}</span></div>` },
      { label: "渠道单号", cell: (row) => `<code>${escapeHtml(row.externalOrderNo)}</code>` },
      { label: "收件人", cell: (row) => escapeHtml(row.recipientName) },
      { label: "商品/数量", align: "right", cell: (row) => `${row.totalQty} 件` },
      { label: "金额", align: "right", cell: (row) => `<strong class="money">${formatMoney(row.amount)}</strong>` },
      { label: "状态", cell: (row) => statusTag(row.status, orderStatuses) },
      { label: "创建时间", cell: (row) => `<span class="muted-text">${escapeHtml(row.createdAt)}</span>` },
      {
        label: "",
        align: "right",
        cell: (row) => {
          const items = [`<button class="table-link" type="button" data-action="order-view" data-id="${row.id}">查看</button>`]
          if (row.status === "PENDING_ALLOCATION") items.push(`<button class="table-link" type="button" data-action="order-allocate" data-id="${row.id}">分配库存</button>`)
          if (["PENDING_ALLOCATION", "ALLOCATED"].includes(row.status)) items.push(`<button class="table-link is-danger" type="button" data-action="order-cancel" data-id="${row.id}">取消</button>`)
          return `<div class="table-actions">${items.join("")}</div>`
        },
      },
    ]
    const rows = orderRows()
    body = `${toolbar(
      `${searchField("orders", filter.keyword, "搜索订单号、外部单号、收件人")}${selectField("状态", "orders", "status", filter.status, [
        { label: "全部状态", value: "" },
        ...Object.entries(orderStatuses).map(([value, meta]) => ({ label: meta[0], value })),
      ])}${queryActions("orders")}`,
      "orders",
    )}${renderTable(columns, rows, { minWidth: 1180, empty: "没有匹配的销售订单" })}${pagination(rows.length, "张订单")}`
  } else {
    const imports = DATA.orders.imports.filter((row) => !importFilter.status || row.status === importFilter.status)
    const columns = [
      { label: "文件", cell: (row) => `<div class="cell-stack"><strong>${escapeHtml(row.fileName)}</strong><span>IMP-${escapeHtml(row.id.replace("import-", "").padStart(4, "0"))}</span></div>` },
      { label: "状态", cell: (row) => statusTag(row.status, importStatuses) },
      { label: "总行数", align: "right", cell: (row) => row.totalRows },
      { label: "成功", align: "right", cell: (row) => `<strong class="delta-up">${row.successRows}</strong>` },
      { label: "失败", align: "right", cell: (row) => `<strong class="${row.failedRows ? "delta-down" : ""}">${row.failedRows}</strong>` },
      { label: "错误摘要", cell: (row) => `<span class="muted-text">${escapeHtml(row.summary)}</span>` },
      { label: "创建时间", cell: (row) => `<span class="muted-text">${escapeHtml(row.createdAt)}</span>` },
      { label: "", align: "right", cell: (row) => `<button class="table-link" type="button" data-action="import-view" data-id="${row.id}">详情</button>` },
    ]
    body = `${toolbar(
      `${selectField("状态", "imports", "status", importFilter.status, [
        { label: "全部状态", value: "" },
        ...Object.entries(importStatuses).map(([value, meta]) => ({ label: meta[0], value })),
      ])}${button("查询", "imports-query", { tone: "primary" })}${button("重置", "imports-reset")}`,
      "imports",
    )}${renderTable(columns, imports, { minWidth: 1050, empty: "没有匹配的导入批次" })}${pagination(imports.length, "个批次")}`
  }
  return `
    ${pageHeader({
      kicker: "Order Management",
      iconName: "clipboard-list",
      title: "订单管理",
      subtitle: "手工建单、模拟渠道和 CSV 批量导入共用同一套去重、库存分配与履约状态。",
      actions,
    })}
    <input id="csv-upload-input" type="file" accept=".csv,text/csv" hidden />
    <section class="surface">
      <div class="tabs">${tabButton("销售订单", tab === "orders", 'data-page-tab="orders" data-value="orders"', DATA.orders.orders.length)}${tabButton("导入批次", tab === "imports", 'data-page-tab="orders" data-value="imports"', DATA.orders.imports.length)}</div>
      ${body}
    </section>`
}

function fulfillmentToolbar() {
  const tab = state.tabs.fulfillment
  const filter = state.filters.fulfillment
  if (tab === "picking") {
    return toolbar(
      `${searchField("fulfillment", filter.keyword, "搜索任务号、订单号、SKU")}${selectField("状态", "fulfillment", "status", filter.status, [
        { label: "全部状态", value: "" },
        ...Object.entries(taskStatuses).map(([value, meta]) => ({ label: meta[0], value })),
      ])}${queryActions("fulfillment")}`,
      "fulfillment",
    )
  }
  return toolbar(`<span class="toolbar-note">${icon(tab === "shipping" ? "truck" : "check-check", 14)}${tab === "shipping" ? "拣货全部完成的订单进入待发货，重复提交相同物流信息不会重复扣库存。" : "每张订单只允许一条成功发货记录。"}</span>`, "fulfillment")
}

function fulfillmentBody() {
  const tab = state.tabs.fulfillment
  if (tab === "picking") {
    const filter = state.filters.fulfillment
    const keyword = filter.keyword.trim().toLowerCase()
    const rows = DATA.fulfillment.pickTasks.filter((row) => {
      if (filter.status && row.status !== filter.status) return false
      if (!keyword) return true
      return [row.taskNo, row.orderNo, row.skuCode, row.skuName].some((value) => String(value).toLowerCase().includes(keyword))
    })
    const columns = [
      { label: "任务 / 订单", cell: (row) => `<div class="cell-stack"><strong>${escapeHtml(row.taskNo)}</strong><span>${escapeHtml(row.orderNo)}</span></div>` },
      { label: "SKU", cell: (row) => `<div class="cell-stack"><strong>${escapeHtml(row.skuCode)}</strong><span>${escapeHtml(row.skuName)}</span></div>` },
      { label: "库位", cell: (row) => `<code>${escapeHtml(row.locationCode)}</code>` },
      { label: "应拣", align: "right", cell: (row) => row.expectedQty },
      { label: "已拣", align: "right", cell: (row) => row.pickedQty },
      { label: "状态", cell: (row) => statusTag(row.status, taskStatuses) },
      {
        label: "",
        align: "right",
        cell: (row) => {
          if (row.status === "PENDING") return `<button class="table-link" type="button" data-action="task-start" data-id="${row.id}">开始拣货</button>`
          if (row.status === "PICKING") return `<button class="table-link" type="button" data-action="task-complete" data-id="${row.id}">完成拣货</button>`
          return `<span class="muted-text">—</span>`
        },
      },
    ]
    return `${fulfillmentToolbar()}${renderTable(columns, rows, { minWidth: 980, empty: "没有匹配的拣货任务" })}${pagination(rows.length, "个任务")}`
  }
  if (tab === "shipping") {
    const columns = [
      { label: "订单", cell: (row) => `<div class="cell-stack"><strong>${escapeHtml(row.orderNo)}</strong><span>${escapeHtml(row.channelCode)}</span></div>` },
      { label: "渠道 / 外部单号", cell: (row) => `<code>${escapeHtml(row.externalOrderNo)}</code>` },
      { label: "收件人", cell: (row) => escapeHtml(row.recipientName) },
      { label: "件数", align: "right", cell: (row) => row.totalQty },
      { label: "创建时间", cell: (row) => `<span class="muted-text">${escapeHtml(row.createdAt)}</span>` },
      { label: "", align: "right", cell: (row) => `<button class="table-link" type="button" data-action="ship-order" data-id="${row.id}">发货</button>` },
    ]
    return `${fulfillmentToolbar()}${renderTable(columns, DATA.fulfillment.readyOrders, { minWidth: 900, empty: "没有待发货订单" })}${pagination(DATA.fulfillment.readyOrders.length, "张待发货订单")}`
  }
  const columns = [
    { label: "发货单号", cell: (row) => `<strong>${escapeHtml(row.shipmentNo)}</strong>` },
    { label: "订单号", cell: (row) => `<code>${escapeHtml(row.orderNo)}</code>` },
    { label: "承运商", cell: (row) => escapeHtml(row.carrier) },
    { label: "物流单号", cell: (row) => `<code>${escapeHtml(row.trackingNo)}</code>` },
    { label: "发货人", cell: (row) => escapeHtml(row.shippedBy) },
    { label: "发货时间", cell: (row) => `<span class="muted-text">${escapeHtml(row.shippedAt)}</span>` },
  ]
  return `${fulfillmentToolbar()}${renderTable(columns, DATA.fulfillment.shipments, { minWidth: 1000, empty: "没有发货记录" })}${pagination(DATA.fulfillment.shipments.length, "条发货记录")}`
}

function renderFulfillment() {
  const tab = state.tabs.fulfillment
  return `
    ${pageHeader({
      kicker: "Fulfillment",
      iconName: "package-check",
      title: "履约管理",
      subtitle: "按库位执行拣货与复核，全部任务完成后录入物流信息并完成出库。",
    })}
    <section class="surface">
      <div class="tabs">
        ${tabButton("拣货任务", tab === "picking", 'data-page-tab="fulfillment" data-value="picking"', DATA.fulfillment.pickTasks.length)}
        ${tabButton("待发货", tab === "shipping", 'data-page-tab="fulfillment" data-value="shipping"', DATA.fulfillment.readyOrders.length)}
        ${tabButton("发货记录", tab === "shipments", 'data-page-tab="fulfillment" data-value="shipments"', DATA.fulfillment.shipments.length)}
      </div>
      ${fulfillmentBody()}
    </section>`
}

function userRows() {
  const filter = state.filters.users
  const keyword = filter.keyword.trim().toLowerCase()
  return DATA.users.filter((row) => {
    if (filter.status && row.status !== filter.status) return false
    if (!keyword) return true
    return [row.username, row.displayName].some((value) => String(value).toLowerCase().includes(keyword))
  })
}

function renderUsers() {
  const filter = state.filters.users
  const rows = userRows()
  const roleNames = new Map(DATA.roles.map((role) => [role.code, role.name]))
  const columns = [
    {
      label: "用户",
      cell: (row) => `<div class="actor-cell"><span class="actor-avatar">${escapeHtml(row.displayName.slice(0, 1).toUpperCase())}</span><div><strong>${escapeHtml(row.displayName)}</strong><span>${escapeHtml(row.username)}</span></div></div>`,
    },
    { label: "角色", cell: (row) => `<div class="tag-list">${row.roles.map((code) => tag(roleNames.get(code) || code, "green")).join("")}</div>` },
    { label: "状态", cell: (row) => tag(row.status === "ACTIVE" ? "启用" : "停用", row.status === "ACTIVE" ? "green" : "neutral") },
    { label: "操作", align: "right", cell: (row) => `<button class="table-link" type="button" data-action="user-edit" data-id="${row.id}">编辑</button>` },
  ]
  return `
    ${pageHeader({
      kicker: "系统管理",
      iconName: "shield-check",
      title: "用户与角色",
      subtitle: "管理后台账号、启停状态和基础角色权限。角色权限同时由服务端校验。",
      actions: button("新建用户", "user-create", { tone: "primary", iconName: "plus" }),
    })}
    <section class="surface">
      ${toolbar(
        `${searchField("users", filter.keyword, "搜索账号或显示名称")}${selectField("状态", "users", "status", filter.status, [
          { label: "全部状态", value: "" },
          { label: "启用", value: "ACTIVE" },
          { label: "停用", value: "INACTIVE" },
        ])}${queryActions("users")}`,
        "users",
      )}
      ${renderTable(columns, rows, { minWidth: 760, empty: "没有符合条件的用户" })}
      ${pagination(rows.length, "个用户")}
    </section>`
}

const auditResourceOptions = [
  { label: "认证", value: "AUTH" },
  { label: "用户", value: "USER" },
  { label: "仓库", value: "WAREHOUSE" },
  { label: "库位", value: "LOCATION" },
  { label: "商品", value: "PRODUCT" },
  { label: "SKU", value: "SKU" },
  { label: "供应商", value: "SUPPLIER" },
  { label: "采购单", value: "PURCHASE_ORDER" },
  { label: "库存调整", value: "INVENTORY_ADJUSTMENT" },
  { label: "订单", value: "ORDER" },
  { label: "订单导入", value: "ORDER_IMPORT" },
  { label: "拣货任务", value: "PICK_TASK" },
  { label: "发货单", value: "SHIPMENT" },
]

const auditActions = {
  LOGIN: "登录",
  CREATE: "新建",
  UPDATE: "编辑",
  SUBMIT: "提交",
  WITHDRAW: "撤回",
  APPROVE: "审核通过",
  REJECT: "驳回",
  CANCEL: "取消",
  RECEIVE: "收货",
  ALLOCATE: "库存分配",
  SIMULATE: "模拟建单",
  UPLOAD: "导入上传",
  START: "开始拣货",
  COMPLETE: "完成拣货",
}

function auditRows() {
  const filter = state.filters.audit
  const keyword = filter.keyword.trim().toLowerCase()
  return DATA.audit.filter((row) => {
    if (filter.resource && row.resource !== filter.resource) return false
    if (filter.result && row.result !== filter.result) return false
    if (!keyword) return true
    return [row.username, row.resourceNo, row.traceId, row.action].some((value) =>
      String(value || "").toLowerCase().includes(keyword),
    )
  })
}

function renderAudit() {
  const filter = state.filters.audit
  const rows = auditRows()
  const resourceNames = new Map(auditResourceOptions.map((item) => [item.value, item.label]))
  const columns = [
    { label: "时间", cell: (row) => `<code>${escapeHtml(row.createdAt)}</code>` },
    { label: "操作人", cell: (row) => `<div class="cell-stack"><strong>${escapeHtml(row.username || "未登录")}</strong><span>#${escapeHtml(row.userId || "-")}</span></div>` },
    { label: "资源", cell: (row) => escapeHtml(resourceNames.get(row.resource) || row.resource) },
    { label: "业务单号", cell: (row) => `<code>${escapeHtml(row.resourceNo || "-")}</code>` },
    { label: "动作", cell: (row) => escapeHtml(auditActions[row.action] || row.action) },
    { label: "结果", cell: (row) => tag(row.result === "SUCCEEDED" ? "成功" : "失败", row.result === "SUCCEEDED" ? "green" : "red") },
    { label: "来源 IP", cell: (row) => `<code>${escapeHtml(row.clientIp || "-")}</code>` },
    { label: "追踪 ID", cell: (row) => `<code class="trace-id">${escapeHtml(row.traceId || "-")}</code>` },
    { label: "", align: "right", cell: (row) => `<button class="table-link" type="button" data-action="audit-view" data-id="${row.id}">详情</button>` },
  ]
  return `
    ${pageHeader({
      kicker: "系统管理",
      iconName: "scroll-text",
      title: "操作日志",
      subtitle: "记录关键业务动作的操作人、结果与追踪 ID，成功与失败均留痕。",
      actions: button("刷新", "audit-refresh", { iconName: "refresh-cw" }),
    })}
    <section class="surface">
      ${toolbar(
        `${searchField("audit", filter.keyword, "搜索操作人、单号或追踪 ID")}${selectField("资源", "audit", "resource", filter.resource, [{ label: "全部资源", value: "" }, ...auditResourceOptions])}${selectField("结果", "audit", "result", filter.result, [
          { label: "全部结果", value: "" },
          { label: "成功", value: "SUCCEEDED" },
          { label: "失败", value: "FAILED" },
        ])}<label class="date-range"><span>${icon("calendar-range", 13)}日期</span><input type="date" data-filter="audit.from" value="${escapeHtml(filter.from)}" /><b>至</b><input type="date" data-filter="audit.to" value="${escapeHtml(filter.to)}" /></label>${queryActions("audit")}`,
        "audit",
      )}
      ${renderTable(columns, rows, { minWidth: 1210, empty: "没有符合条件的操作日志" })}
      ${pagination(rows.length, "条日志")}
    </section>`
}

function resourceRows() {
  const rows = []
  DATA.resources
    .filter((item) => item.type === "MENU")
    .forEach((menu) => {
      rows.push({ ...menu, level: 0 })
      DATA.resources
        .filter((item) => item.parentCode === menu.code)
        .forEach((action) => rows.push({ ...action, level: 1 }))
    })
  return rows
}

function renderRbac() {
  const tab = state.tabs.rbac
  let body = ""
  const actions =
    tab === "roles"
      ? button("新建角色", "rbac-create", { tone: "primary", iconName: "plus" })
      : tab === "grants"
        ? `${button("重置", "rbac-reset", { iconName: "rotate-ccw" })}${button("保存授权", "rbac-save", { tone: "primary", iconName: "save" })}`
        : ""
  if (tab === "roles") {
    const columns = [
      { label: "角色", cell: (row) => `<div class="module-cell">${icon("key-round", 15)}<strong>${escapeHtml(row.name)}</strong></div>` },
      { label: "编码", cell: (row) => `<code>${escapeHtml(row.code)}</code>` },
      { label: "用户数", cell: (row) => row.userCount ?? 0 },
      { label: "资源数", cell: (row) => row.resourceCount ?? 0 },
      {
        label: "",
        align: "right",
        cell: (row) => `<div class="table-actions"><button class="table-link" type="button" data-action="rbac-rename" data-id="${row.code}">重命名</button><button class="table-link is-danger" type="button" data-action="rbac-delete" data-id="${row.code}" ${row.code === "ADMIN" ? "disabled" : ""}>删除</button></div>`,
      },
    ]
    body = `${renderTable(columns, DATA.roles, { minWidth: 820 })}`
  } else if (tab === "resources") {
    const columns = [
      { label: "名称", cell: (row) => `<span class="resource-name ${row.level ? "is-child" : ""}">${escapeHtml(row.name)}</span>` },
      { label: "编码", cell: (row) => `<code>${escapeHtml(row.code)}</code>` },
      { label: "类型", cell: (row) => tag(row.type === "MENU" ? "菜单" : "操作", row.type === "MENU" ? "blue" : "neutral") },
      { label: "路由", cell: (row) => `<code>${escapeHtml(row.routePath || "-")}</code>` },
      { label: "说明", cell: (row) => `<span class="muted-text">${escapeHtml(row.description)}</span>` },
    ]
    body = `<div class="surface-note">${icon("layers", 15)}资源由系统内置，菜单决定页面入口，操作决定接口权限，页面不提供增删改。</div>${renderTable(columns, resourceRows(), { minWidth: 900 })}`
  } else {
    const role = DATA.roles.find((item) => item.code === state.rbac.role) || DATA.roles[0]
    const grantedCount = DATA.resources.filter((item) => state.rbac.granted.has(item.code)).length
    body = `
      <div class="grant-toolbar">
        <div class="grant-role"><span>角色</span><select data-rbac-role>${DATA.roles.map((item) => `<option value="${item.code}" ${item.code === role.code ? "selected" : ""}>${escapeHtml(item.name)}</option>`).join("")}</select><small>已授 ${grantedCount} / ${DATA.resources.length} 项</small></div>
        <div class="table-actions"><button class="btn btn--small" type="button" data-action="rbac-select-all">全选</button><button class="btn btn--small" type="button" data-action="rbac-clear">清空</button></div>
      </div>
      <div class="permission-list">
        ${DATA.resources
          .map(
            (item) => `
              <label class="permission-row ${item.type === "ACTION" ? "is-child" : ""}">
                <input type="checkbox" data-grant="${item.code}" ${state.rbac.granted.has(item.code) ? "checked" : ""} ${item.code === "system:manage" && role.code === "ADMIN" ? "disabled" : ""} />
                <span class="permission-check"></span>
                <span class="permission-copy"><strong>${escapeHtml(item.name)}</strong><small>${escapeHtml(item.code)}</small></span>
                <span class="permission-description">${escapeHtml(item.description)}</span>
                <span class="permission-type">${item.type === "MENU" ? "菜单" : "操作"}</span>
              </label>`,
          )
          .join("")}
      </div>
      ${role.code === "ADMIN" ? `<p class="surface-note">${icon("lock-keyhole", 14)}管理员角色的 system:manage 已锁定，避免误配置后无法再进入本页面。</p>` : ""}`
  }
  return `
    ${pageHeader({
      kicker: "系统管理",
      iconName: "key-round",
      title: "角色与权限",
      subtitle: "资源是系统内置的菜单与操作，角色可增删，权限就是角色拥有的资源集合。",
      actions,
    })}
    <section class="rbac-section">
      <div class="tabs">${tabButton("角色", tab === "roles", 'data-page-tab="rbac" data-value="roles"', DATA.roles.length)}${tabButton("资源", tab === "resources", 'data-page-tab="rbac" data-value="resources"', DATA.resources.length)}${tabButton("权限", tab === "grants", 'data-page-tab="rbac" data-value="grants"')}</div>
      <div class="surface ${tab === "grants" ? "surface--flush" : ""}">${body}</div>
    </section>`
}

function fieldMarkup(label, name, value = "", options = {}) {
  const {
    type = "text",
    placeholder = "",
    required = false,
    rows = 0,
    selectOptions = null,
    disabled = false,
  } = options
  const requiredMark = required ? " <b>*</b>" : ""
  const control =
    selectOptions !== null
      ? `<select name="${name}" ${disabled ? "disabled" : ""}>${selectOptions
          .map(
            (option) =>
              `<option value="${escapeHtml(option.value)}" ${String(option.value) === String(value) ? "selected" : ""}>${escapeHtml(option.label)}</option>`,
          )
          .join("")}</select>`
      : rows
        ? `<textarea name="${name}" rows="${rows}" placeholder="${escapeHtml(placeholder)}" ${disabled ? "disabled" : ""}>${escapeHtml(value)}</textarea>`
        : `<input name="${name}" type="${type}" value="${escapeHtml(value)}" placeholder="${escapeHtml(placeholder)}" ${disabled ? "disabled" : ""} />`
  return `<label class="field"><span>${escapeHtml(label)}${requiredMark}</span>${control}</label>`
}

function openOverlay({ title, kicker = "", body, footer = "", wide = false }) {
  overlayRoot.innerHTML = `
    <div class="overlay">
      <button class="overlay-backdrop" type="button" data-action="close-overlay" aria-label="关闭"></button>
      <aside class="drawer ${wide ? "drawer--wide" : ""}" role="dialog" aria-modal="true" aria-labelledby="drawerTitle">
        <header class="drawer-head">
          <div><span>${escapeHtml(kicker)}</span><h2 id="drawerTitle">${escapeHtml(title)}</h2></div>
          <button type="button" data-action="close-overlay" aria-label="关闭">${icon("x", 17)}</button>
        </header>
        <div class="drawer-body">${body}</div>
        ${footer ? `<footer class="drawer-footer">${footer}</footer>` : ""}
      </aside>
    </div>`
  document.body.classList.add("overlay-open")
  renderIcons()
  overlayRoot.querySelector("input, select, textarea, button")?.focus()
}

function closeOverlay() {
  overlayRoot.innerHTML = ""
  document.body.classList.remove("overlay-open")
}

function detailMeta(items) {
  return `<dl class="detail-meta">${items
    .map(([label, value]) => `<dt>${escapeHtml(label)}</dt><dd>${value}</dd>`)
    .join("")}</dl>`
}

function lineTable(lines, type = "purchase") {
  if (type === "order") {
    return `<div class="mini-table"><div class="mini-head"><span>SKU</span><b>订购</b><b>已分配</b><b>已发货</b><b>单价</b></div>${lines
      .map(
        (line) => `<div class="mini-row"><span><strong>${escapeHtml(line.skuCode)}</strong><small>${escapeHtml(line.skuName)}</small></span><b>${line.orderedQty}</b><b>${line.allocatedQty}</b><b>${line.shippedQty}</b><b>${formatMoney(line.unitPrice)}</b></div>`,
      )
      .join("")}</div>`
  }
  return `<div class="mini-table"><div class="mini-head"><span>SKU</span><b>采购数</b><b>已收</b><b>单价</b><b>金额</b></div>${lines
    .map(
      (line) => `<div class="mini-row"><span><strong>${escapeHtml(line.skuCode)}</strong><small>${escapeHtml(line.skuName)}</small></span><b>${line.orderedQty}</b><b>${line.receivedQty}</b><b>${formatMoney(line.unitPrice)}</b><b>${formatMoney(line.orderedQty * line.unitPrice)}</b></div>`,
    )
    .join("")}</div>`
}

function openMasterDrawer(mode, id = "") {
  const tab = state.tabs.master
  const definition = masterTabDefs.find((item) => item.key === tab)
  const row = id ? DATA.master[tab].find((item) => item.id === id) : null
  let context = ""
  if (tab === "locations") {
    context = fieldMarkup("所属仓库", "warehouseId", row?.warehouseId || "wh-1", {
      required: true,
      selectOptions: DATA.master.warehouses.map((item) => ({ label: `${item.code} · ${item.name}`, value: item.id })),
    })
  }
  if (tab === "skus") {
    context = fieldMarkup("所属商品", "productId", row?.productId || "prod-1", {
      required: true,
      selectOptions: DATA.master.products.map((item) => ({ label: `${item.code} · ${item.name}`, value: item.id })),
    })
  }
  const extra =
    tab === "skus"
      ? `${fieldMarkup("规格", "specification", row?.specification || "", { placeholder: "颜色、尺寸或包装规格" })}${fieldMarkup("条码", "barcode", row?.barcode || "", { placeholder: "输入商品条码" })}${fieldMarkup("计量单位", "unit", row?.unit || "件", { required: true })}`
      : tab === "suppliers"
        ? `${fieldMarkup("联系人", "contactName", row?.contactName || "")}${fieldMarkup("联系电话", "phone", row?.phone || "")}`
        : ""
  openOverlay({
    kicker: "基础资料",
    title: `${mode === "edit" ? "编辑" : "新建"}${definition.label}`,
    body: `
      <form class="drawer-form" data-form-type="master" data-tab="${tab}" data-edit-id="${id}">
        <p class="form-note">带 * 的字段为必填项。保存后会立即更新当前列表。</p>
        ${context}
        ${fieldMarkup(`${definition.label}编码`, "code", row?.code || "", { required: true, placeholder: "由字母、数字或短横线组成" })}
        ${fieldMarkup(`${definition.label}名称`, "name", row?.name || "", { required: true })}
        ${extra}
        ${fieldMarkup("状态", "status", row?.status || "ACTIVE", { selectOptions: [{ label: "启用", value: "ACTIVE" }, { label: "停用", value: "INACTIVE" }] })}
        <input type="hidden" name="id" value="${escapeHtml(id)}" />
      </form>`,
    footer: `${button("取消", "close-overlay")}${button(mode === "edit" ? "保存修改" : "创建", "submit-active-form", { tone: "primary" })}`,
  })
}

function openProcurementDetail(row) {
  openOverlay({
    kicker: "采购单详情",
    title: row.orderNo,
    wide: true,
    body: `
      ${detailMeta([
        ["供应商", escapeHtml(row.supplierName)],
        ["收货仓库", escapeHtml(row.warehouseName)],
        ["采购金额", `<strong>${formatMoney(row.amount)}</strong>`],
        ["状态", statusTag(row.status, purchaseStatuses)],
        ["创建时间", escapeHtml(row.createdAt)],
      ])}
      <h3 class="drawer-section-title">采购明细</h3>
      ${lineTable(row.lines)}
    `,
    footer: button("关闭", "close-overlay"),
  })
}

function openProcurementCreate() {
  openOverlay({
    kicker: "采购管理",
    title: "新建采购单",
    wide: true,
    body: `
      <form class="drawer-form" data-form-type="procurement-create">
        <div class="form-grid">
          ${fieldMarkup("供应商", "supplier", DATA.master.suppliers[0].name, { required: true, selectOptions: DATA.master.suppliers.filter((item) => item.status === "ACTIVE").map((item) => ({ label: `${item.code} · ${item.name}`, value: item.name })) })}
          ${fieldMarkup("收货仓库", "warehouse", DATA.master.warehouses[0].name, { required: true, selectOptions: DATA.master.warehouses.filter((item) => item.status === "ACTIVE").map((item) => ({ label: `${item.code} · ${item.name}`, value: item.name })) })}
        </div>
        <div class="line-editor">
          <h3>采购明细</h3>
          <p>同一 SKU 只能添加一次。</p>
          <div class="line-editor-grid">
            ${fieldMarkup("SKU", "sku", DATA.master.skus[0].code, { selectOptions: DATA.master.skus.filter((item) => item.status === "ACTIVE").map((item) => ({ label: `${item.code} · ${item.name}`, value: item.code })) })}
            ${fieldMarkup("采购数量", "qty", "100", { type: "number", required: true })}
            ${fieldMarkup("采购单价", "price", "12.60", { type: "number", required: true })}
          </div>
        </div>
      </form>`,
    footer: `${button("取消", "close-overlay")}${button("创建采购单", "submit-active-form", { tone: "primary" })}`,
  })
}

function openInventoryAdjustment() {
  openOverlay({
    kicker: "库存管理",
    title: "库存调整",
    wide: true,
    body: `
      <form class="drawer-form" data-form-type="inventory-adjust">
        <p class="form-note">正数增加库存，负数减少库存。过账后记录不可修改或删除。</p>
        ${fieldMarkup("调整原因", "reason", "", { required: true, placeholder: "例如：盘点差异、样品领用", rows: 3 })}
        <div class="line-editor">
          <h3>调整明细</h3>
          <div class="line-editor-grid line-editor-grid--four">
            ${fieldMarkup("SKU", "sku", DATA.master.skus[0].code, { selectOptions: DATA.master.skus.filter((item) => item.status === "ACTIVE").map((item) => ({ label: `${item.code} · ${item.name}`, value: item.code })) })}
            ${fieldMarkup("仓库", "warehouse", DATA.master.warehouses[0].name, { selectOptions: DATA.master.warehouses.filter((item) => item.status === "ACTIVE").map((item) => ({ label: item.name, value: item.name })) })}
            ${fieldMarkup("库位", "location", DATA.master.locations[0].code, { selectOptions: DATA.master.locations.filter((item) => item.status === "ACTIVE").map((item) => ({ label: item.code, value: item.code })) })}
            ${fieldMarkup("调整数量", "qty", "-2", { type: "number" })}
          </div>
        </div>
      </form>`,
    footer: `${button("取消", "close-overlay")}${button("确认过账", "submit-active-form", { tone: "primary" })}`,
  })
}

function openOrderCreate(mode) {
  openOverlay({
    kicker: "订单管理",
    title: mode === "manual" ? "手工创建订单" : "生成模拟渠道订单",
    wide: true,
    body: `
      <form class="drawer-form" data-form-type="order-create" data-mode="${mode}">
        <div class="form-grid">
          ${fieldMarkup("渠道标识", "channel", mode === "manual" ? "MANUAL" : "SIMULATION", { disabled: mode !== "manual" })}
          ${fieldMarkup("外部订单号", "externalNo", mode === "manual" ? "" : "自动生成", { placeholder: mode === "manual" ? "请输入外部订单号" : "", disabled: mode !== "manual" })}
          ${fieldMarkup("收件人", "recipient", "", { required: true })}
          ${fieldMarkup("联系电话", "phone", "", { required: true })}
        </div>
        ${fieldMarkup("收货地址", "address", "", { required: true, rows: 2, placeholder: "请输入完整收货地址" })}
        ${fieldMarkup("订单备注", "remark", "", { rows: 2, placeholder: "选填" })}
        <div class="line-editor">
          <h3>订单明细</h3>
          <div class="line-editor-grid">
            ${fieldMarkup("SKU", "sku", DATA.master.skus[0].code, { selectOptions: DATA.master.skus.filter((item) => item.status === "ACTIVE").map((item) => ({ label: `${item.code} · ${item.name}`, value: item.code })) })}
            ${fieldMarkup("数量", "qty", "1", { type: "number" })}
            ${fieldMarkup("单价", "price", "89.00", { type: "number" })}
          </div>
        </div>
      </form>`,
    footer: `${button("取消", "close-overlay")}${button(mode === "manual" ? "创建订单" : "生成订单", "submit-active-form", { tone: "primary" })}`,
  })
}

function openOrderDetail(row) {
  openOverlay({
    kicker: "订单详情",
    title: row.orderNo,
    wide: true,
    body: `
      ${detailMeta([
        ["外部单号", `<code>${escapeHtml(row.externalOrderNo)}</code>`],
        ["订单来源", escapeHtml(row.channelCode)],
        ["收件人", `${escapeHtml(row.recipientName)} · 138****6802`],
        ["订单金额", `<strong>${formatMoney(row.amount)}</strong>`],
        ["状态", statusTag(row.status, orderStatuses)],
        ["创建时间", escapeHtml(row.createdAt)],
      ])}
      <div class="address-block">${icon("map-pin", 15)}浙江省杭州市余杭区仓前街道文一西路 969 号 6 幢</div>
      <h3 class="drawer-section-title">订单明细</h3>
      ${lineTable(row.lines, "order")}
    `,
    footer: button("关闭", "close-overlay"),
  })
}

function openImportDetail(row) {
  openOverlay({
    kicker: "导入批次",
    title: row.fileName,
    body: `
      ${detailMeta([
        ["状态", statusTag(row.status, importStatuses)],
        ["总行数", String(row.totalRows)],
        ["成功", `<strong class="delta-up">${row.successRows}</strong>`],
        ["失败", `<strong class="${row.failedRows ? "delta-down" : ""}">${row.failedRows}</strong>`],
        ["错误摘要", escapeHtml(row.summary)],
        ["创建时间", escapeHtml(row.createdAt)],
      ])}
      <h3 class="drawer-section-title">错误明细</h3>
      <div class="error-list">
        <div><span>第 8 行</span><code>ORDER_EXTERNAL_NO_REQUIRED</code><p>缺少外部订单号</p></div>
        <div><span>第 17 行</span><code>ORDER_SKU_NOT_FOUND</code><p>SKU 编码不存在或已停用</p></div>
      </div>`,
    footer: button("关闭", "close-overlay"),
  })
}

function openCompleteTask(row) {
  openOverlay({
    kicker: "拣货任务",
    title: "完成拣货",
    body: `
      <form class="drawer-form" data-form-type="task-complete" data-id="${row.id}">
        ${detailMeta([["任务号", escapeHtml(row.taskNo)], ["订单号", escapeHtml(row.orderNo)], ["SKU", `${escapeHtml(row.skuCode)} · ${escapeHtml(row.skuName)}`], ["库位", escapeHtml(row.locationCode)]])}
        ${fieldMarkup("实际拣货数量", "qty", String(row.expectedQty), { type: "number", required: true })}
        <p class="form-note">首版要求实际拣货数量等于应拣数量。</p>
      </form>`,
    footer: `${button("取消", "close-overlay")}${button("确认完成", "submit-active-form", { tone: "primary" })}`,
  })
}

function openShipOrder(row) {
  openOverlay({
    kicker: "待发货订单",
    title: `订单发货 · ${row.orderNo}`,
    body: `
      <form class="drawer-form" data-form-type="ship-order" data-id="${row.id}">
        ${detailMeta([["订单", escapeHtml(row.orderNo)], ["外部单号", escapeHtml(row.externalOrderNo)], ["收件人", escapeHtml(row.recipientName)], ["件数", `${row.totalQty} 件`]])}
        ${fieldMarkup("物流承运商", "carrier", "", { required: true, placeholder: "例如：顺丰速运" })}
        ${fieldMarkup("物流单号", "trackingNo", "", { required: true, placeholder: "请输入物流单号" })}
        <p class="form-note">确认后订单进入已发货状态并扣减库存。</p>
      </form>`,
    footer: `${button("取消", "close-overlay")}${button("确认发货", "submit-active-form", { tone: "primary" })}`,
  })
}

function openUserDrawer(mode, id = "") {
  const row = id ? DATA.users.find((item) => item.id === id) : null
  openOverlay({
    kicker: "系统管理",
    title: mode === "edit" ? "编辑用户" : "新建用户",
    body: `
      <form class="drawer-form" data-form-type="user" data-edit-id="${id}">
        ${fieldMarkup("账号", "username", row?.username || "", { required: true, disabled: mode === "edit", placeholder: "例如 buyer01" })}
        ${fieldMarkup("显示名称", "displayName", row?.displayName || "", { required: true, placeholder: "例如 采购员一号" })}
        ${fieldMarkup(mode === "edit" ? "重置密码" : "初始密码", "password", "", { type: "password", required: mode !== "edit", placeholder: mode === "edit" ? "留空则不修改密码" : "至少 8 个字符" })}
        ${fieldMarkup("角色", "role", row?.roles[0] || "PURCHASER", { required: true, selectOptions: DATA.roles.map((item) => ({ label: item.name, value: item.code })) })}
        ${fieldMarkup("账号状态", "status", row?.status || "ACTIVE", { selectOptions: [{ label: "启用", value: "ACTIVE" }, { label: "停用", value: "INACTIVE" }] })}
      </form>`,
    footer: `${button("取消", "close-overlay")}${button(mode === "edit" ? "保存修改" : "创建用户", "submit-active-form", { tone: "primary" })}`,
  })
}

function openAuditDetail(row) {
  const resource = auditResourceOptions.find((item) => item.value === row.resource)?.label || row.resource
  openOverlay({
    kicker: "操作日志",
    title: "日志明细",
    wide: true,
    body: `
      ${detailMeta([
        ["时间", `<code>${escapeHtml(row.createdAt)}</code>`],
        ["操作人", escapeHtml(row.username || "未登录")],
        ["资源", `${escapeHtml(resource)} · ${escapeHtml(auditActions[row.action] || row.action)}`],
        ["业务单号", `<code>${escapeHtml(row.resourceNo || "-")}</code>`],
        ["结果", tag(row.result === "SUCCEEDED" ? "成功" : "失败", row.result === "SUCCEEDED" ? "green" : "red")],
        ["来源 IP", `<code>${escapeHtml(row.clientIp || "-")}</code>`],
        ["追踪 ID", `<code class="wrap-code">${escapeHtml(row.traceId || "-")}</code>`],
      ])}
      <h3 class="drawer-section-title">请求快照</h3>
      <pre class="json-block">${escapeHtml(row.detail || "（无明细）")}</pre>`,
    footer: button("关闭", "close-overlay"),
  })
}

function openRoleDrawer(mode, code = "") {
  const row = code ? DATA.roles.find((item) => item.code === code) : null
  openOverlay({
    kicker: "角色与权限",
    title: mode === "create" ? "新建角色" : "重命名角色",
    body: `
      <form class="drawer-form" data-form-type="role" data-mode="${mode}" data-code="${escapeHtml(code)}">
        ${fieldMarkup("角色编码", "code", row?.code || "", { required: true, disabled: mode === "edit", placeholder: "例如 AFTER_SALES" })}
        ${fieldMarkup("角色名称", "name", row?.name || "", { required: true, placeholder: "例如 售后专员" })}
      </form>`,
    footer: `${button("取消", "close-overlay")}${button("保存", "submit-active-form", { tone: "primary" })}`,
  })
}

function submitActiveForm() {
  const form = overlayRoot.querySelector(".drawer-form")
  if (!form) return
  const type = form.dataset.formType
  if (type === "master") {
    const values = Object.fromEntries(new FormData(form).entries())
    if (!values.code || !values.name) return showToast("请填写编码和名称")
    const tab = form.dataset.tab
    const editId = form.dataset.editId
    const existing = editId ? DATA.master[tab].find((row) => row.id === editId) : null
    const next = { ...(existing || { id: `local-${Date.now()}` }), code: values.code, name: values.name, status: values.status }
    if (tab === "locations") {
      next.warehouseId = values.warehouseId
      next.warehouseName = DATA.master.warehouses.find((row) => row.id === values.warehouseId)?.name || ""
    }
    if (tab === "skus") {
      next.productId = values.productId
      next.productName = DATA.master.products.find((row) => row.id === values.productId)?.name || ""
      next.specification = values.specification
      next.barcode = values.barcode
      next.unit = values.unit
    }
    if (tab === "suppliers") {
      next.contactName = values.contactName
      next.phone = values.phone
    }
    if (existing) Object.assign(existing, next)
    else DATA.master[tab].unshift(next)
    closeOverlay()
    render()
    return showToast(editId ? "修改已保存" : "创建成功")
  }
  if (type === "procurement-create") {
    const values = Object.fromEntries(new FormData(form).entries())
    const sku = DATA.master.skus.find((item) => item.code === values.sku) || DATA.master.skus[0]
    const qty = Number(values.qty || 0)
    const price = Number(values.price || 0)
    DATA.procurement.unshift({
      id: `po-local-${Date.now()}`,
      orderNo: `PO-261220-${1009 + DATA.procurement.length}`,
      supplierName: values.supplier,
      warehouseName: values.warehouse,
      status: "DRAFT",
      amount: qty * price,
      createdAt: "2026-12-20 12:58:31",
      lines: [{ skuCode: sku.code, skuName: sku.name, orderedQty: qty, receivedQty: 0, unitPrice: price }],
    })
    closeOverlay()
    render()
    return showToast("采购单已创建")
  }
  if (type === "inventory-adjust") {
    const values = Object.fromEntries(new FormData(form).entries())
    if (!values.reason) return showToast("请填写调整原因")
    DATA.inventory.adjustments.unshift({
      id: `adj-local-${Date.now()}`,
      adjustmentNo: `ADJ-261220-${1002 + DATA.inventory.adjustments.length}`,
      reason: values.reason,
      lineCount: 1,
      status: "POSTED",
      createdAt: "2026-12-20 12:58:31",
    })
    closeOverlay()
    state.tabs.inventory = "adjustments"
    render()
    return showToast("库存调整已过账")
  }
  if (type === "order-create") {
    const values = Object.fromEntries(new FormData(form).entries())
    if (!values.recipient || !values.address) return showToast("请完整填写收件信息")
    const sku = DATA.master.skus.find((item) => item.code === values.sku) || DATA.master.skus[0]
    const qty = Number(values.qty || 1)
    const price = Number(values.price || 0)
    DATA.orders.orders.unshift({
      id: `order-local-${Date.now()}`,
      orderNo: `SO-261220-${87 + DATA.orders.orders.length}`,
      sourceType: form.dataset.mode === "manual" ? "MANUAL" : "CHANNEL",
      channelCode: form.dataset.mode === "manual" ? values.channel : "SIMULATION",
      externalOrderNo: form.dataset.mode === "manual" ? values.externalNo : `EXT-20261220-00${88 + DATA.orders.orders.length}`,
      recipientName: values.recipient,
      totalQty: qty,
      amount: qty * price,
      status: "PENDING_ALLOCATION",
      createdAt: "2026-12-20 12:58:31",
      lines: [{ skuCode: sku.code, skuName: sku.name, orderedQty: qty, allocatedQty: 0, shippedQty: 0, unitPrice: price }],
    })
    closeOverlay()
    render()
    return showToast("订单已创建")
  }
  if (type === "task-complete") {
    const row = DATA.fulfillment.pickTasks.find((item) => item.id === form.dataset.id)
    if (row) {
      row.status = "PICKED"
      row.pickedQty = row.expectedQty
    }
    closeOverlay()
    render()
    return showToast("拣货任务已完成")
  }
  if (type === "ship-order") {
    const values = Object.fromEntries(new FormData(form).entries())
    if (!values.carrier || !values.trackingNo) return showToast("请填写物流承运商和物流单号")
    closeOverlay()
    render()
    return showToast("订单已发货并扣减库存")
  }
  if (type === "user") {
    const values = Object.fromEntries(new FormData(form).entries())
    if (!values.displayName || !values.username || !values.role) return showToast("请完整填写用户信息")
    const editId = form.dataset.editId
    const existing = editId ? DATA.users.find((item) => item.id === editId) : null
    const next = {
      ...(existing || { id: `user-local-${Date.now()}` }),
      username: values.username,
      displayName: values.displayName,
      roles: [values.role],
      status: values.status,
    }
    if (existing) Object.assign(existing, next)
    else DATA.users.unshift(next)
    closeOverlay()
    render()
    return showToast(editId ? "用户已保存" : "用户已创建")
  }
  if (type === "role") {
    const values = Object.fromEntries(new FormData(form).entries())
    if (!values.code || !values.name) return showToast("请填写角色编码和名称")
    if (form.dataset.mode === "create") {
      DATA.roles.push({ code: values.code.toUpperCase(), name: values.name, userCount: 0, resourceCount: 0 })
    } else {
      const role = DATA.roles.find((item) => item.code === form.dataset.code)
      if (role) role.name = values.name
    }
    closeOverlay()
    render()
    return showToast("角色已保存")
  }
}

function updateRow(action, id) {
  if (action === "purchase-submit") {
    const row = DATA.procurement.find((item) => item.id === id)
    if (row) row.status = "PENDING_APPROVAL"
    showToast("采购单已提交审核")
  }
  if (action === "purchase-approve") {
    const row = DATA.procurement.find((item) => item.id === id)
    if (row) row.status = "APPROVED"
    showToast("采购单已审核通过")
  }
  if (action === "purchase-receive") {
    const row = DATA.procurement.find((item) => item.id === id)
    if (row) row.status = "RECEIVING"
    showToast("采购收货已入账")
  }
  if (action === "purchase-cancel") {
    const row = DATA.procurement.find((item) => item.id === id)
    if (row) row.status = "CANCELLED"
    showToast("采购单已取消")
  }
  if (action === "order-allocate") {
    const row = DATA.orders.orders.find((item) => item.id === id)
    if (row) row.status = "ALLOCATED"
    showToast("库存分配成功")
  }
  if (action === "order-cancel") {
    const row = DATA.orders.orders.find((item) => item.id === id)
    if (row) row.status = "CANCELLED"
    showToast("订单已取消")
  }
  if (action === "task-start") {
    const row = DATA.fulfillment.pickTasks.find((item) => item.id === id)
    if (row) row.status = "PICKING"
    showToast("拣货任务已开始")
  }
  render()
}

function handleAction(action, id, element) {
  if (action === "toggle-sidebar") {
    state.sidebarCollapsed = !state.sidebarCollapsed
    safeStorageSet("flownex.canvas.sidebar", state.sidebarCollapsed ? "collapsed" : "expanded")
    return render()
  }
  if (action === "toggle-mobile") {
    state.mobileMenuOpen = !state.mobileMenuOpen
    return render()
  }
  if (action === "close-mobile") {
    state.mobileMenuOpen = false
    return render()
  }
  if (action === "toggle-user-menu") {
    state.userMenuOpen = !state.userMenuOpen
    return render()
  }
  if (action === "logout") {
    window.location.hash = "login"
    return
  }
  if (action === "fill-demo") {
    const form = document.querySelector("[data-form='login']")
    if (form) {
      form.elements.username.value = "admin"
      form.elements.password.value = "flownex_dev_admin"
    }
    return
  }
  if (action === "close-overlay") return closeOverlay()
  if (action === "submit-active-form") return submitActiveForm()
  if (action === "refresh-dashboard" || action.endsWith("-refresh")) {
    renderIcons()
    return showToast("列表已刷新")
  }
  if (action.endsWith("-query")) return render()
  if (action.endsWith("-reset")) {
    const scope = action.replace("-reset", "")
    state.filters[scope] = Object.fromEntries(Object.keys(state.filters[scope]).map((key) => [key, key === "status" && scope === "fulfillment" ? "PENDING" : ""]))
    return render()
  }
  if (action === "master-create") return openMasterDrawer("create")
  if (action === "master-edit") {
    const row = DATA.master[state.tabs.master].find((item) => item.id === id)
    if (row) openMasterDrawer("edit", row.id)
    return
  }
  if (action === "procurement-create") return openProcurementCreate()
  if (action === "procurement-view") {
    const row = DATA.procurement.find((item) => item.id === id)
    if (row) openProcurementDetail(row)
    return
  }
  if (["purchase-submit", "purchase-approve", "purchase-receive", "purchase-cancel", "order-allocate", "order-cancel", "task-start"].includes(action)) {
    return updateRow(action, id)
  }
  if (action === "inventory-adjust") return openInventoryAdjustment()
  if (action === "order-manual") return openOrderCreate("manual")
  if (action === "order-simulate") return openOrderCreate("simulate")
  if (action === "order-view") {
    const row = DATA.orders.orders.find((item) => item.id === id)
    if (row) openOrderDetail(row)
    return
  }
  if (action === "import-view") {
    const row = DATA.orders.imports.find((item) => item.id === id)
    if (row) openImportDetail(row)
    return
  }
  if (action === "import-upload") {
    document.querySelector("#csv-upload-input")?.click()
    return
  }
  if (action === "task-complete") {
    const row = DATA.fulfillment.pickTasks.find((item) => item.id === id)
    if (row) openCompleteTask(row)
    return
  }
  if (action === "ship-order") {
    const row = DATA.fulfillment.readyOrders.find((item) => item.id === id)
    if (row) openShipOrder(row)
    return
  }
  if (action === "user-create") return openUserDrawer("create")
  if (action === "user-edit") return openUserDrawer("edit", id)
  if (action === "audit-view") {
    const row = DATA.audit.find((item) => item.id === id)
    if (row) openAuditDetail(row)
    return
  }
  if (action === "rbac-create") return openRoleDrawer("create")
  if (action === "rbac-rename") return openRoleDrawer("edit", id)
  if (action === "rbac-delete") {
    if (id === "ADMIN") return
    const index = DATA.roles.findIndex((item) => item.code === id)
    if (index >= 0) DATA.roles.splice(index, 1)
    showToast("角色已删除")
    return render()
  }
  if (action === "rbac-select-all") {
    state.rbac.granted = new Set(DATA.resources.map((item) => item.code))
    return render()
  }
  if (action === "rbac-clear") {
    state.rbac.granted = new Set(["system:manage"])
    return render()
  }
  if (action === "rbac-reset") {
    state.rbac.granted = new Set(DATA.resources.filter((item) => item.granted).map((item) => item.code))
    return render()
  }
  if (action === "rbac-save") {
    showToast("授权已保存，已登录用户的下一次请求即生效")
    return
  }
}

document.addEventListener("click", (event) => {
  const pageTab = event.target.closest("[data-page-tab]")
  if (pageTab) {
    state.tabs[pageTab.dataset.pageTab] = pageTab.dataset.value
    if (pageTab.dataset.pageTab === "master") {
      state.filters.master = { keyword: "", status: "", warehouseId: "", productId: "" }
    }
    if (pageTab.dataset.pageTab === "inventory") {
      state.filters.inventory = { sku: "", warehouse: "", location: "", type: "" }
    }
    return render()
  }

  const goNode = event.target.closest("[data-go]")
  if (goNode) {
    window.location.hash = goNode.dataset.go
    return
  }

  const actionNode = event.target.closest("[data-action]")
  if (actionNode) {
    event.preventDefault()
    handleAction(actionNode.dataset.action, actionNode.dataset.id || "", actionNode)
  }
})

document.addEventListener("input", (event) => {
  const node = event.target.closest("[data-filter]")
  if (!node) return
  const [scope, key] = node.dataset.filter.split(".")
  state.filters[scope][key] = node.value
})

document.addEventListener("change", (event) => {
  const filterNode = event.target.closest("[data-filter]")
  if (filterNode) {
    const [scope, key] = filterNode.dataset.filter.split(".")
    state.filters[scope][key] = filterNode.value
    return
  }
  const grantNode = event.target.closest("[data-grant]")
  if (grantNode) {
    if (grantNode.checked) state.rbac.granted.add(grantNode.dataset.grant)
    else state.rbac.granted.delete(grantNode.dataset.grant)
    return
  }
  const roleNode = event.target.closest("[data-rbac-role]")
  if (roleNode) {
    state.rbac.role = roleNode.value
    render()
    return
  }
  const fileNode = event.target.closest("#csv-upload-input")
  if (fileNode && fileNode.files?.[0]) {
    const fileName = fileNode.files[0].name
    DATA.orders.imports.unshift({
      id: `import-local-${Date.now()}`,
      fileName,
      status: "PROCESSING",
      totalRows: 0,
      successRows: 0,
      failedRows: 0,
      summary: "文件已进入处理队列",
      createdAt: "2026-12-20 12:58:31",
    })
    state.tabs.orders = "imports"
    render()
    showToast(`CSV 已进入处理队列：${fileName}`)
  }
})

document.addEventListener("input", (event) => {
  const search = event.target.closest(".search-field input")
  if (search && event.key !== "Enter") return
})

document.addEventListener("keydown", (event) => {
  if (event.key === "Enter" && event.target.matches(".search-field input")) {
    event.preventDefault()
    render()
  }
  if (event.key === "Escape") {
    if (overlayRoot.innerHTML) closeOverlay()
    else if (state.userMenuOpen) {
      state.userMenuOpen = false
      render()
    }
  }
  if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === "k") {
    event.preventDefault()
    document.querySelector(".global-search input")?.focus()
  }
})

document.addEventListener("submit", (event) => {
  const form = event.target.closest("[data-form='login']")
  if (!form) return
  event.preventDefault()
  window.location.hash = "dashboard"
})

window.addEventListener("hashchange", () => {
  closeOverlay()
  state.route = parseRoute()
  state.mobileMenuOpen = false
  state.userMenuOpen = false
  render()
})

function render() {
  app.innerHTML = state.route === "login" ? renderLogin() : renderShell()
  document.title = `${routeMeta[state.route]?.title || "FlowNex"} · FlowNex`
  renderIcons()
}

render()
