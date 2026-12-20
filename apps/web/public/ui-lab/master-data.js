const masterTabs = [
  { key: "warehouses", label: "仓库", icon: "warehouse" },
  { key: "locations", label: "库位", icon: "map-pin" },
  { key: "products", label: "商品", icon: "package" },
  { key: "skus", label: "SKU", icon: "barcode" },
  { key: "suppliers", label: "供应商", icon: "truck" },
]

const masterData = {
  warehouses: [
    { id: "wh-1", code: "WH-01", name: "FlowNex 主仓", status: "ACTIVE" },
    { id: "wh-2", code: "WH-02", name: "华东周转仓", status: "ACTIVE" },
    { id: "wh-3", code: "WH-03", name: "华南退货仓", status: "INACTIVE" },
    { id: "wh-4", code: "WH-04", name: "临时备货仓", status: "ACTIVE" },
  ],
  locations: [
    { id: "loc-1", warehouseId: "wh-1", warehouseName: "FlowNex 主仓", code: "A-01-01", name: "小件区 A01 第 1 排", status: "ACTIVE" },
    { id: "loc-2", warehouseId: "wh-1", warehouseName: "FlowNex 主仓", code: "A-01-03", name: "小件区 A01 第 3 排", status: "ACTIVE" },
    { id: "loc-3", warehouseId: "wh-1", warehouseName: "FlowNex 主仓", code: "A-02-02", name: "小件区 A02 第 2 排", status: "ACTIVE" },
    { id: "loc-4", warehouseId: "wh-1", warehouseName: "FlowNex 主仓", code: "B-01-04", name: "包材区 B01 第 4 排", status: "ACTIVE" },
    { id: "loc-5", warehouseId: "wh-1", warehouseName: "FlowNex 主仓", code: "C-02-01", name: "大件区 C02 第 1 排", status: "ACTIVE" },
    { id: "loc-6", warehouseId: "wh-2", warehouseName: "华东周转仓", code: "EA-01-01", name: "华东临时存储位", status: "INACTIVE" },
  ],
  products: [
    { id: "prod-1", code: "PRD-240101", name: "轻量仓储箱", status: "ACTIVE" },
    { id: "prod-2", code: "PRD-240102", name: "封箱胶带", status: "ACTIVE" },
    { id: "prod-3", code: "PRD-240103", name: "防震填充纸", status: "ACTIVE" },
    { id: "prod-4", code: "PRD-240104", name: "标签纸", status: "ACTIVE" },
    { id: "prod-5", code: "PRD-231218", name: "旧款包装内衬", status: "INACTIVE" },
  ],
  skus: [
    { id: "sku-1", productId: "prod-1", productName: "轻量仓储箱", code: "SKU-240118", name: "轻量仓储箱 · 中号", specification: "400 × 300 × 260 mm", barcode: "6970001000189", unit: "个", status: "ACTIVE" },
    { id: "sku-2", productId: "prod-1", productName: "轻量仓储箱", code: "SKU-240119", name: "轻量仓储箱 · 大号", specification: "520 × 380 × 320 mm", barcode: "6970001000196", unit: "个", status: "ACTIVE" },
    { id: "sku-3", productId: "prod-2", productName: "封箱胶带", code: "SKU-240207", name: "封箱胶带 · 透明", specification: "48 mm × 60 m", barcode: "6970001002076", unit: "卷", status: "ACTIVE" },
    { id: "sku-4", productId: "prod-2", productName: "封箱胶带", code: "SKU-240208", name: "封箱胶带 · 米黄", specification: "48 mm × 60 m", barcode: "6970001002083", unit: "卷", status: "ACTIVE" },
    { id: "sku-5", productId: "prod-3", productName: "防震填充纸", code: "SKU-240319", name: "防震填充纸 · 卷装", specification: "300 mm × 50 m", barcode: "6970001003196", unit: "卷", status: "ACTIVE" },
    { id: "sku-6", productId: "prod-4", productName: "标签纸", code: "SKU-240401", name: "标签纸 · 100 × 80 mm", specification: "500 张 / 卷", barcode: "6970001004018", unit: "卷", status: "INACTIVE" },
  ],
  suppliers: [
    { id: "sup-1", code: "SUP-001", name: "华东包装材料有限公司", contactName: "周睿", phone: "021-6388 1026", status: "ACTIVE" },
    { id: "sup-2", code: "SUP-002", name: "苏州恒达纸品有限公司", contactName: "陈宇", phone: "0512-6678 2001", status: "ACTIVE" },
    { id: "sup-3", code: "SUP-003", name: "宁波顺捷物流用品有限公司", contactName: "许宁", phone: "0574-8732 1168", status: "ACTIVE" },
    { id: "sup-4", code: "SUP-004", name: "杭州旧物包装厂", contactName: "沈岚", phone: "0571-8820 3095", status: "INACTIVE" },
  ],
}

const tabByKey = Object.fromEntries(masterTabs.map((tab) => [tab.key, tab]))
const themeNames = {
  studio: "画布",
  ledger: "台账",
  nightops: "夜航",
  atlas: "库图",
  tiles: "色块",
}

const states = Object.fromEntries(
  Object.keys(themeNames).map((theme) => [
    theme,
    {
      tab: "warehouses",
      search: "",
      status: "",
      warehouseId: "",
      productId: "",
    },
  ]),
)

const navItems = [
  { label: "工作台", icon: "layout-dashboard" },
  { label: "主数据", icon: "boxes", active: true },
  { label: "采购管理", icon: "shopping-cart" },
  { label: "库存管理", icon: "warehouse" },
  { label: "订单管理", icon: "clipboard-list" },
  { label: "履约管理", icon: "truck" },
]

function escapeHtml(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
}

function statusLabel(status) {
  return status === "ACTIVE" ? "启用" : "停用"
}

function statusMarkup(status, theme) {
  return `<span class="md-status md-status--${theme} ${status === "ACTIVE" ? "is-active" : "is-inactive"}"><i></i>${statusLabel(status)}</span>`
}

function navMarkup(theme) {
  return navItems
    .map(
      (item) => `
        <button class="md-nav-item ${item.active ? "is-active" : ""}" type="button">
          <i data-lucide="${item.icon}"></i>
          <span>${item.label}</span>
          ${theme === "nightops" ? "<small>·</small>" : ""}
        </button>`,
    )
    .join("")
}

function tabsMarkup(state, theme) {
  return `
    <div class="md-tabs md-tabs--${theme}" role="tablist" aria-label="主数据类型">
      ${masterTabs
        .map(
          (tab) => `
            <button
              class="md-tab ${state.tab === tab.key ? "is-active" : ""}"
              type="button"
              role="tab"
              aria-selected="${state.tab === tab.key}"
              data-md-tab="${tab.key}"
            >
              <i data-lucide="${tab.icon}"></i>
              <span>${tab.label}</span>
              <b>${masterData[tab.key].length}</b>
            </button>`,
        )
        .join("")}
    </div>`
}

function filterOptionsMarkup(state) {
  if (state.tab === "locations") {
    return `
      <label class="md-select-wrap">
        <span>仓库</span>
        <select data-md-filter="warehouseId">
          <option value="">全部仓库</option>
          ${masterData.warehouses
            .map(
              (row) =>
                `<option value="${row.id}" ${state.warehouseId === row.id ? "selected" : ""}>${escapeHtml(row.code)} · ${escapeHtml(row.name)}</option>`,
            )
            .join("")}
        </select>
      </label>`
  }

  if (state.tab === "skus") {
    return `
      <label class="md-select-wrap">
        <span>商品</span>
        <select data-md-filter="productId">
          <option value="">全部商品</option>
          ${masterData.products
            .map(
              (row) =>
                `<option value="${row.id}" ${state.productId === row.id ? "selected" : ""}>${escapeHtml(row.code)} · ${escapeHtml(row.name)}</option>`,
            )
            .join("")}
        </select>
      </label>`
  }

  return ""
}

function toolbarMarkup(state, theme) {
  const definition = tabByKey[state.tab]
  return `
    <div class="md-toolbar md-toolbar--${theme}">
      <div class="md-filters">
        <label class="md-search">
          <i data-lucide="search"></i>
          <input
            type="search"
            data-md-filter="search"
            value="${escapeHtml(state.search)}"
            placeholder="搜索${definition.label}编码或名称"
          />
        </label>
        ${filterOptionsMarkup(state)}
        <label class="md-select-wrap">
          <span>状态</span>
          <select data-md-filter="status">
            <option value="">全部状态</option>
            <option value="ACTIVE" ${state.status === "ACTIVE" ? "selected" : ""}>启用</option>
            <option value="INACTIVE" ${state.status === "INACTIVE" ? "selected" : ""}>停用</option>
          </select>
        </label>
        <button class="md-button md-button--query" type="button" data-md-action="query">查询</button>
        <button class="md-button md-button--quiet" type="button" data-md-action="reset">重置</button>
      </div>
      <button class="md-refresh" type="button" data-md-action="refresh" aria-label="刷新列表" title="刷新列表">
        <i data-lucide="refresh-cw"></i>
      </button>
    </div>`
}

function filteredRows(state) {
  const keyword = state.search.trim().toLowerCase()
  return masterData[state.tab].filter((row) => {
    if (state.status && row.status !== state.status) return false
    if (state.tab === "locations" && state.warehouseId && row.warehouseId !== state.warehouseId) return false
    if (state.tab === "skus" && state.productId && row.productId !== state.productId) return false
    if (!keyword) return true
    return [
      row.code,
      row.name,
      row.warehouseName,
      row.productName,
      row.specification,
      row.barcode,
      row.contactName,
      row.phone,
    ]
      .filter(Boolean)
      .some((value) => String(value).toLowerCase().includes(keyword))
  })
}

function tableHeadMarkup(state) {
  const labels = {
    warehouses: ["仓库编码", "仓库名称", "状态", ""],
    locations: ["仓库", "库位编码", "库位名称", "状态", ""],
    products: ["商品编码", "商品名称", "状态", ""],
    skus: ["SKU", "所属商品", "规格", "条码", "单位", "状态", ""],
    suppliers: ["供应商", "联系人", "联系电话", "状态", ""],
  }
  return `<tr>${labels[state.tab].map((label) => `<th>${label}</th>`).join("")}</tr>`
}

function tableRowMarkup(row, state, theme) {
  const editButton = `<button class="md-edit" type="button" data-md-action="edit" data-id="${row.id}"><i data-lucide="pencil"></i><span>编辑</span></button>`
  if (state.tab === "warehouses") {
    return `<tr><td><code>${escapeHtml(row.code)}</code></td><td><strong>${escapeHtml(row.name)}</strong></td><td>${statusMarkup(row.status, theme)}</td><td>${editButton}</td></tr>`
  }
  if (state.tab === "locations") {
    return `<tr><td>${escapeHtml(row.warehouseName)}</td><td><code>${escapeHtml(row.code)}</code></td><td><strong>${escapeHtml(row.name)}</strong></td><td>${statusMarkup(row.status, theme)}</td><td>${editButton}</td></tr>`
  }
  if (state.tab === "products") {
    return `<tr><td><code>${escapeHtml(row.code)}</code></td><td><strong>${escapeHtml(row.name)}</strong></td><td>${statusMarkup(row.status, theme)}</td><td>${editButton}</td></tr>`
  }
  if (state.tab === "skus") {
    return `
      <tr>
        <td><div class="md-cell-stack"><strong>${escapeHtml(row.code)} · ${escapeHtml(row.name)}</strong><span>${escapeHtml(row.barcode || "无条码")}</span></div></td>
        <td>${escapeHtml(row.productName)}</td>
        <td>${escapeHtml(row.specification || "—")}</td>
        <td><code>${escapeHtml(row.barcode || "—")}</code></td>
        <td>${escapeHtml(row.unit)}</td>
        <td>${statusMarkup(row.status, theme)}</td>
        <td>${editButton}</td>
      </tr>`
  }
  return `
    <tr>
      <td><div class="md-cell-stack"><strong>${escapeHtml(row.name)}</strong><span>${escapeHtml(row.code)}</span></div></td>
      <td>${escapeHtml(row.contactName || "—")}</td>
      <td><code>${escapeHtml(row.phone || "—")}</code></td>
      <td>${statusMarkup(row.status, theme)}</td>
      <td>${editButton}</td>
    </tr>`
}

function tableMarkup(state, theme) {
  const rows = filteredRows(state)
  return `
    <div class="md-table-wrap md-table-wrap--${theme}">
      <table class="md-table md-table--${theme} md-table--${state.tab}">
        <thead>${tableHeadMarkup(state)}</thead>
        <tbody>
          ${
            rows.length
              ? rows.map((row) => tableRowMarkup(row, state, theme)).join("")
              : `<tr class="md-empty"><td colspan="7"><i data-lucide="search-x"></i><strong>没有匹配的数据</strong><span>调整关键词或筛选条件后重试。</span></td></tr>`
          }
        </tbody>
      </table>
    </div>
    <footer class="md-pagination md-pagination--${theme}">
      <span>共 ${rows.length} 条</span>
      <div>
        <select aria-label="每页条数"><option>20 条 / 页</option><option>50 条 / 页</option><option>100 条 / 页</option></select>
        <button type="button" class="is-current">1</button>
        <button type="button" disabled><i data-lucide="chevron-right"></i></button>
      </div>
    </footer>`
}

function pageBodyMarkup(state, theme) {
  const definition = tabByKey[state.tab]
  return `
    <header class="md-page-head md-page-head--${theme}">
      <div>
        <p class="md-kicker"><i data-lucide="boxes"></i> 基础资料</p>
        <h1>主数据</h1>
        <p class="md-page-description">维护仓库、库位、商品、SKU 与供应商，所有业务单据从这里取用启用数据。</p>
      </div>
      <button class="md-create md-create--${theme}" type="button" data-md-action="create">
        <i data-lucide="plus"></i>
        新建${definition.label}
      </button>
    </header>
    <section class="md-surface md-surface--${theme}">
      ${tabsMarkup(state, theme)}
      ${toolbarMarkup(state, theme)}
      ${tableMarkup(state, theme)}
    </section>`
}

function studioTemplate(state) {
  return `
    <div class="md-studio">
      <aside class="md-studio-rail">
        <a class="md-studio-logo" href="#" aria-label="FlowNex"><span>F</span></a>
        <nav class="md-studio-nav md-studio-nav--rail" aria-label="主导航">${navMarkup("studio")}</nav>
        <div class="md-studio-rail-foot">
          <button type="button" aria-label="设置"><i data-lucide="settings-2"></i></button>
          <span>林</span>
        </div>
      </aside>
      <div class="md-studio-shell">
        <header class="md-studio-top">
          <div><h2>主数据</h2><p>12月20日，周日 · 本地单仓</p></div>
          <label class="md-studio-search"><i data-lucide="search"></i><input placeholder="搜索订单、SKU、供应商" /></label>
          <div class="md-studio-top-right">
            <span><i></i> 系统正常</span>
            <button type="button" aria-label="通知"><i data-lucide="bell"></i></button>
            <b>林</b>
          </div>
        </header>
        <main class="md-studio-main">${pageBodyMarkup(state, "studio")}</main>
      </div>
    </div>`
}

function ledgerTemplate(state) {
  return `
    <div class="md-ledger">
      <header class="md-ledger-header">
        <a class="md-ledger-brand" href="#"><span>F</span><b>FlowNex</b></a>
        <nav class="md-ledger-nav" aria-label="主导航">
          <button type="button">工作台</button>
          <button class="is-active" type="button">主数据</button>
          <button type="button">采购</button>
          <button type="button">库存</button>
          <button type="button">订单</button>
          <button type="button">履约</button>
        </nav>
        <div class="md-ledger-tools"><button type="button" aria-label="搜索"><i data-lucide="search"></i></button><span>2026 / 12 / 20</span><b>林雅 · 管理员</b></div>
      </header>
      <main class="md-ledger-main">
        <div class="md-ledger-ticker"><span><i data-lucide="radio"></i> FlowNex 单组织</span><span>基础资料 5 类</span><span>启用记录 ${Object.values(masterData).reduce((sum, rows) => sum + rows.filter((row) => row.status === "ACTIVE").length, 0)}</span><span class="md-ledger-ticker-right">最后同步 12:48:06</span></div>
        ${pageBodyMarkup(state, "ledger")}
      </main>
    </div>`
}

function nightTemplate(state) {
  return `
    <div class="md-night">
      <aside class="md-night-sidebar">
        <div class="md-night-brand"><span>F</span><div><b>FlowNex</b><small>OPERATIONS CLOUD</small></div></div>
        <div class="md-night-workspace"><span>当前工作空间</span><b>FlowNex 单仓</b><small>Docker · localhost</small></div>
        <nav class="md-night-nav md-night-nav--rail" aria-label="主导航">${navMarkup("nightops")}</nav>
        <div class="md-night-foot"><i></i><div><b>运行环境正常</b><small>4 / 4 服务在线</small></div></div>
      </aside>
      <div class="md-night-shell">
        <header class="md-night-top">
          <div><span class="md-night-clock" data-md-clock>12:48:06</span><small><i data-lucide="refresh-cw"></i> 秒级刷新</small></div>
          <div><button type="button" aria-label="通知"><i data-lucide="bell"></i><span>3</span></button><b>林</b><span><strong>林雅</strong><small>系统管理员</small></span></div>
        </header>
        <main class="md-night-main">
          <div class="md-night-context"><span><i></i> 基础资料控制台</span><small>5 类实体 · 25 条记录</small></div>
          ${pageBodyMarkup(state, "nightops")}
        </main>
      </div>
    </div>`
}

function atlasTemplate(state) {
  return `
    <div class="md-atlas">
      <header class="md-atlas-header">
        <a class="md-atlas-brand" href="#"><span><i data-lucide="orbit"></i></span><div><b>FlowNex</b><small>仓储运营</small></div></a>
        <nav class="md-atlas-nav" aria-label="主导航">
          <button type="button"><i data-lucide="layout-dashboard"></i> 总览</button>
          <button class="is-active" type="button"><i data-lucide="boxes"></i> 主数据</button>
          <button type="button"><i data-lucide="shopping-cart"></i> 采购</button>
          <button type="button"><i data-lucide="warehouse"></i> 库存</button>
          <button type="button"><i data-lucide="clipboard-list"></i> 订单</button>
          <button type="button"><i data-lucide="truck"></i> 履约</button>
        </nav>
        <div class="md-atlas-account"><button type="button" aria-label="搜索"><i data-lucide="search"></i></button><span>林</span></div>
      </header>
      <main class="md-atlas-main">
        <div class="md-atlas-context"><span>WH-01 · 主仓</span><span>基础资料域</span><span>12月20日 12:48</span></div>
        ${pageBodyMarkup(state, "atlas")}
      </main>
    </div>`
}

function tilesTemplate(state) {
  return `
    <div class="md-tiles">
      <header class="md-tiles-header">
        <a class="md-tiles-brand" href="#"><span>F</span><b>FlowNex</b></a>
        <nav class="md-tiles-nav" aria-label="主导航">
          <button type="button">工作台</button>
          <button class="is-active" type="button">主数据</button>
          <button type="button">采购</button>
          <button type="button">库存</button>
          <button type="button">订单</button>
          <button type="button">履约</button>
        </nav>
        <div class="md-tiles-account"><button type="button" aria-label="通知"><i data-lucide="bell"></i></button><div><b>林雅</b><small>管理员</small></div><span>林</span></div>
      </header>
      <main class="md-tiles-main">
        <div class="md-tiles-context"><span>12月20日 · 周日 · 12:48</span><span>基础资料</span></div>
        ${pageBodyMarkup(state, "tiles")}
      </main>
    </div>`
}

const templates = {
  studio: studioTemplate,
  ledger: ledgerTemplate,
  nightops: nightTemplate,
  atlas: atlasTemplate,
  tiles: tilesTemplate,
}

const conceptNodes = Object.fromEntries(
  [...document.querySelectorAll("[data-concept]")].map((node) => [node.dataset.concept, node]),
)

function renderIcons() {
  if (window.lucide) {
    window.lucide.createIcons({ attrs: { "stroke-width": 1.8 } })
  }
}

function updateClock() {
  document.querySelectorAll("[data-md-clock]").forEach((clock) => {
    clock.textContent = new Intl.DateTimeFormat("zh-CN", {
      hour: "2-digit",
      minute: "2-digit",
      second: "2-digit",
      hour12: false,
    }).format(new Date())
  })
}

function renderTheme(theme) {
  const node = conceptNodes[theme]
  if (!node) return
  node.innerHTML = templates[theme](states[theme])
  renderIcons()
  updateClock()
}

function renderAllThemes() {
  Object.keys(themeNames).forEach(renderTheme)
}

function currentTabLabel(state) {
  return tabByKey[state.tab].label
}

function openDrawer(theme, mode, id = "") {
  const state = states[theme]
  const tab = tabByKey[state.tab]
  const row = id ? masterData[state.tab].find((item) => item.id === id) : null
  const title = `${mode === "edit" ? "编辑" : "新建"}${tab.label}`
  const contextField =
    state.tab === "locations"
      ? `
        <label class="md-field">
          <span>所属仓库 <b>*</b></span>
          <select name="warehouseId" required>
            <option value="">选择仓库</option>
            ${masterData.warehouses
              .map((item) => `<option value="${item.id}" ${row?.warehouseId === item.id ? "selected" : item.id === "wh-1" && !row ? "selected" : ""}>${escapeHtml(item.code)} · ${escapeHtml(item.name)}</option>`)
              .join("")}
          </select>
        </label>`
      : state.tab === "skus"
        ? `
        <label class="md-field">
          <span>所属商品 <b>*</b></span>
          <select name="productId" required>
            <option value="">选择商品</option>
            ${masterData.products
              .map((item) => `<option value="${item.id}" ${row?.productId === item.id ? "selected" : item.id === "prod-1" && !row ? "selected" : ""}>${escapeHtml(item.code)} · ${escapeHtml(item.name)}</option>`)
              .join("")}
          </select>
        </label>`
        : ""

  const extraFields =
    state.tab === "skus"
      ? `
        <label class="md-field"><span>规格</span><input name="specification" value="${escapeHtml(row?.specification || "")}" placeholder="颜色、尺寸或包装规格" /></label>
        <label class="md-field"><span>条码</span><input name="barcode" value="${escapeHtml(row?.barcode || "")}" placeholder="输入商品条码" /></label>
        <label class="md-field"><span>计量单位 <b>*</b></span><input name="unit" value="${escapeHtml(row?.unit || "件")}" placeholder="件 / 箱 / 个" required /></label>`
      : state.tab === "suppliers"
        ? `
        <label class="md-field"><span>联系人</span><input name="contactName" value="${escapeHtml(row?.contactName || "")}" placeholder="输入联系人姓名" /></label>
        <label class="md-field"><span>联系电话</span><input name="phone" value="${escapeHtml(row?.phone || "")}" placeholder="输入联系电话" /></label>`
        : ""

  const root = document.querySelector("#md-drawer-root")
  root.innerHTML = `
    <div class="md-drawer-backdrop" data-md-action="drawer-close"></div>
    <aside class="md-drawer md-drawer--${theme}" role="dialog" aria-modal="true" aria-labelledby="mdDrawerTitle">
      <header class="md-drawer-head">
        <div><span>基础资料</span><h2 id="mdDrawerTitle">${title}</h2></div>
        <button type="button" data-md-action="drawer-close" aria-label="关闭"><i data-lucide="x"></i></button>
      </header>
      <form class="md-drawer-form" data-md-form data-theme="${theme}" data-tab="${state.tab}" data-mode="${mode}" data-id="${id}">
        <p class="md-drawer-note">带 * 的字段为必填项。保存后会立即更新当前列表。</p>
        ${contextField}
        <label class="md-field"><span>${tab.label}编码 <b>*</b></span><input name="code" value="${escapeHtml(row?.code || "")}" placeholder="由字母、数字或短横线组成" required /></label>
        <label class="md-field"><span>${tab.label}名称 <b>*</b></span><input name="name" value="${escapeHtml(row?.name || "")}" placeholder="输入${tab.label}名称" required /></label>
        ${extraFields}
        <label class="md-field">
          <span>状态</span>
          <select name="status">
            <option value="ACTIVE" ${row?.status !== "INACTIVE" ? "selected" : ""}>启用</option>
            <option value="INACTIVE" ${row?.status === "INACTIVE" ? "selected" : ""}>停用</option>
          </select>
        </label>
        <footer class="md-drawer-actions">
          <button type="button" class="md-drawer-cancel" data-md-action="drawer-close">取消</button>
          <button type="submit" class="md-drawer-save">${mode === "edit" ? "保存修改" : "创建"}</button>
        </footer>
      </form>
    </aside>`
  renderIcons()
  root.querySelector("input[name='code']")?.focus()
}

function closeDrawer() {
  document.querySelector("#md-drawer-root").innerHTML = ""
}

function showToast(message) {
  const toast = document.querySelector("#md-toast")
  toast.textContent = message
  toast.classList.add("is-visible")
  window.clearTimeout(showToast.timer)
  showToast.timer = window.setTimeout(() => toast.classList.remove("is-visible"), 2200)
}

function saveDrawer(form) {
  const theme = form.dataset.theme
  const tab = form.dataset.tab
  const mode = form.dataset.mode
  const id = form.dataset.id
  const values = Object.fromEntries(new FormData(form).entries())
  if (!String(values.code || "").trim() || !String(values.name || "").trim()) {
    showToast("请填写编码和名称")
    return
  }
  if (tab === "locations" && !values.warehouseId) {
    showToast("请选择所属仓库")
    return
  }
  if (tab === "skus" && (!values.productId || !String(values.unit || "").trim())) {
    showToast("请选择所属商品并填写计量单位")
    return
  }

  const list = masterData[tab]
  const existing = mode === "edit" ? list.find((row) => row.id === id) : null
  const next = {
    ...(existing || { id: `new-${Date.now()}` }),
    code: String(values.code).trim(),
    name: String(values.name).trim(),
    status: values.status,
  }
  if (tab === "locations") {
    next.warehouseId = values.warehouseId
    next.warehouseName = masterData.warehouses.find((row) => row.id === values.warehouseId)?.name || ""
  }
  if (tab === "skus") {
    next.productId = values.productId
    next.productName = masterData.products.find((row) => row.id === values.productId)?.name || ""
    next.specification = String(values.specification || "").trim()
    next.barcode = String(values.barcode || "").trim()
    next.unit = String(values.unit || "").trim()
  }
  if (tab === "suppliers") {
    next.contactName = String(values.contactName || "").trim()
    next.phone = String(values.phone || "").trim()
  }

  if (existing) {
    Object.assign(existing, next)
  } else {
    list.unshift(next)
  }
  closeDrawer()
  renderTheme(theme)
  showToast(mode === "edit" ? "修改已保存" : "创建成功")
}

function handleNodeAction(event) {
  const actionNode = event.target.closest("[data-md-action]")
  const tabNode = event.target.closest("[data-md-tab]")
  const theme = event.currentTarget.dataset.concept
  if (tabNode) {
    const state = states[theme]
    state.tab = tabNode.dataset.mdTab
    state.search = ""
    state.status = ""
    state.warehouseId = ""
    state.productId = ""
    renderTheme(theme)
    return
  }
  if (!actionNode) return
  const action = actionNode.dataset.mdAction
  const state = states[theme]
  if (action === "create") openDrawer(theme, "create")
  if (action === "edit") openDrawer(theme, "edit", actionNode.dataset.id)
  if (action === "query") renderTheme(theme)
  if (action === "reset") {
    state.search = ""
    state.status = ""
    state.warehouseId = ""
    state.productId = ""
    renderTheme(theme)
  }
  if (action === "refresh") {
    renderTheme(theme)
    showToast("列表已刷新")
  }
}

function handleNodeInput(event) {
  const target = event.target.closest("[data-md-filter]")
  if (!target) return
  const theme = event.currentTarget.dataset.concept
  states[theme][target.dataset.mdFilter] = target.value
  if (event.type === "change" && target.tagName === "SELECT") renderTheme(theme)
}

function handleNodeKeydown(event) {
  const target = event.target.closest("[data-md-filter='search']")
  if (target && event.key === "Enter") {
    event.preventDefault()
    renderTheme(event.currentTarget.dataset.concept)
  }
}

Object.entries(conceptNodes).forEach(([theme, node]) => {
  node.addEventListener("click", handleNodeAction)
  node.addEventListener("input", handleNodeInput)
  node.addEventListener("change", handleNodeInput)
  node.addEventListener("keydown", handleNodeKeydown)
})

document.addEventListener("click", (event) => {
  if (event.target.closest("[data-md-action='drawer-close']")) closeDrawer()
})

document.addEventListener("submit", (event) => {
  const form = event.target.closest("[data-md-form]")
  if (!form) return
  event.preventDefault()
  saveDrawer(form)
})

document.addEventListener("keydown", (event) => {
  if (event.key === "Escape") closeDrawer()
})

const switchButtons = [...document.querySelectorAll(".switcher-button")]
const themeOrder = ["studio", "ledger", "nightops", "atlas", "tiles"]

function showConcept(name, updateUrl = true) {
  const target = themeOrder.includes(name) ? name : "studio"
  Object.entries(conceptNodes).forEach(([theme, node]) => {
    node.hidden = theme !== target
  })
  switchButtons.forEach((button) => {
    const active = button.dataset.target === target
    button.classList.toggle("is-active", active)
    button.setAttribute("aria-pressed", String(active))
  })
  document.title = `FlowNex 主数据 · ${themeNames[target]}方案`
  if (updateUrl && window.location.hash !== `#${target}`) {
    window.history.replaceState(null, "", `#${target}`)
  }
  window.scrollTo({ top: 0, behavior: "instant" })
  renderIcons()
}

switchButtons.forEach((button) => {
  button.addEventListener("click", () => showConcept(button.dataset.target))
})

document.addEventListener("keydown", (event) => {
  if (event.target instanceof HTMLInputElement || event.target instanceof HTMLSelectElement) return
  if (event.key === "Escape") return
  const index = Number(event.key) - 1
  if (index >= 0 && index < themeOrder.length) showConcept(themeOrder[index])
})

window.addEventListener("hashchange", () => showConcept(window.location.hash.slice(1), false))

renderAllThemes()
showConcept(window.location.hash.slice(1) || "studio", false)
window.setInterval(updateClock, 1000)
