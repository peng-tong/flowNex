<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { RouterView, useRoute, useRouter } from 'vue-router'
import {
  Boxes,
  ClipboardList,
  KeyRound,
  LayoutDashboard,
  LogOut,
  Menu,
  PackageCheck,
  ScrollText,
  Settings2,
  ShoppingCart,
  Warehouse,
  X,
} from '@lucide/vue'
import BrandMark from '@/components/BrandMark.vue'
import { useSessionStore } from '@/stores/session'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const mobileOpen = ref(false)
const loggingOut = ref(false)

const navItems = [
  { name: 'dashboard', label: '工作台', icon: LayoutDashboard },
  {
    name: 'master-data',
    label: '主数据',
    icon: Boxes,
    permissions: ['masterdata:manage', 'supplier:manage'],
  },
  {
    name: 'procurement',
    label: '采购管理',
    icon: ShoppingCart,
    permission: 'purchase:view',
  },
  {
    name: 'inventory',
    label: '库存管理',
    icon: Warehouse,
    permission: 'inventory:view',
  },
  {
    name: 'orders',
    label: '订单管理',
    icon: ClipboardList,
    permission: 'order:view',
  },
  {
    name: 'fulfillment',
    label: '履约管理',
    icon: PackageCheck,
    permission: 'fulfillment:pick',
  },
  {
    name: 'system',
    label: '系统管理',
    icon: Settings2,
    permission: 'system:manage',
  },
  {
    name: 'audit',
    label: '操作日志',
    icon: ScrollText,
    permission: 'operation:audit',
  },
  {
    name: 'roles',
    label: '角色与权限',
    icon: KeyRound,
    permission: 'system:manage',
  },
]

const pageTitle = computed(() => String(route.meta.title || 'FlowNex'))
const visibleNavItems = computed(() =>
  navItems.filter(
    (item) =>
      (!('permission' in item) ||
        !item.permission ||
        session.hasPermission(item.permission)) &&
      (!('permissions' in item) ||
        !item.permissions ||
        item.permissions.some((permission) =>
          session.hasPermission(permission),
        )),
  ),
)
const initials = computed(() => {
  const name = session.user?.displayName || session.user?.username || 'F'
  return name.slice(0, 1).toUpperCase()
})
const roleLabel = computed(() => {
  const role = session.primaryRole
  return (
    {
      ADMIN: '系统管理员',
      PURCHASER: '采购员',
      WAREHOUSE_OPERATOR: '仓库操作员',
    }[role] || role
  )
})

function navigate(name: string): void {
  mobileOpen.value = false
  void router.push({ name })
}

async function logout(): Promise<void> {
  if (loggingOut.value) return
  loggingOut.value = true
  try {
    await session.logout()
  } finally {
    loggingOut.value = false
    await router.replace({ name: 'login' })
  }
}

function handleEscape(event: KeyboardEvent): void {
  if (event.key === 'Escape') {
    mobileOpen.value = false
  }
}

onMounted(() => window.addEventListener('keydown', handleEscape))
onBeforeUnmount(() => window.removeEventListener('keydown', handleEscape))
</script>

<template>
  <div class="app-shell">
    <aside class="app-sidebar" :class="{ 'is-open': mobileOpen }">
      <div class="sidebar-head">
        <BrandMark />
        <button
          class="mobile-close"
          type="button"
          aria-label="关闭导航"
          @click="mobileOpen = false"
        >
          <X :size="18" />
        </button>
      </div>

      <div class="workspace-label">
        <span>工作空间</span>
        <strong>单组织运营</strong>
      </div>

      <nav class="sidebar-nav" aria-label="主导航">
        <button
          v-for="item in visibleNavItems"
          :key="item.name"
          class="nav-item"
          :class="{ active: route.name === item.name }"
          type="button"
          @click="navigate(item.name)"
        >
          <component :is="item.icon" :size="17" :stroke-width="1.8" />
          <span>{{ item.label }}</span>
        </button>
      </nav>

      <div class="sidebar-foot">
        <div class="environment-row">
          <span class="environment-dot" />
          <div>
            <strong>Docker 环境</strong>
            <small>localhost</small>
          </div>
        </div>
        <span class="version mono">v0.1.0</span>
      </div>
    </aside>

    <button
      v-if="mobileOpen"
      class="sidebar-overlay"
      type="button"
      aria-label="关闭导航"
      @click="mobileOpen = false"
    />

    <section class="app-frame">
      <header class="topbar">
        <div class="topbar-left">
          <button
            class="icon-button menu-button"
            type="button"
            aria-label="打开导航"
            @click="mobileOpen = true"
          >
            <Menu :size="19" />
          </button>
          <div>
            <span class="topbar-eyebrow">FlowNex / 运营中台</span>
            <strong class="topbar-title">{{ pageTitle }}</strong>
          </div>
        </div>

        <div class="topbar-right">
          <div class="user-copy">
            <strong>{{ session.user?.displayName }}</strong>
            <span>{{ roleLabel }}</span>
          </div>
          <div class="user-avatar" aria-hidden="true">{{ initials }}</div>
          <a-tooltip title="退出登录">
            <button
              class="icon-button"
              type="button"
              :disabled="loggingOut"
              aria-label="退出登录"
              @click="logout"
            >
              <LogOut :size="18" />
            </button>
          </a-tooltip>
        </div>
      </header>

      <main class="app-main">
        <RouterView />
      </main>
    </section>
  </div>
</template>

<style scoped>
.app-shell {
  display: flex;
  min-height: 100vh;
  background: var(--canvas);
}

.app-sidebar {
  position: fixed;
  inset: 0 auto 0 0;
  z-index: 30;
  display: flex;
  width: 236px;
  flex-direction: column;
  padding: 20px 14px 16px;
  background: var(--brand-900);
  color: #eaf3ed;
}

.sidebar-head {
  display: flex;
  min-height: 44px;
  align-items: center;
  justify-content: space-between;
  padding: 0 8px;
}

.mobile-close {
  display: none;
  border: 0;
  background: transparent;
  color: #dce9e1;
}

.workspace-label {
  display: grid;
  gap: 3px;
  margin: 28px 10px 12px;
  padding-bottom: 13px;
  border-bottom: 1px solid rgba(235, 245, 239, 0.1);
}

.workspace-label span {
  color: rgba(234, 243, 237, 0.46);
  font-size: 10px;
  font-weight: 650;
  letter-spacing: 0.12em;
}

.workspace-label strong {
  font-size: 13px;
  font-weight: 560;
}

.sidebar-nav {
  display: grid;
  gap: 4px;
}

.nav-item {
  position: relative;
  display: grid;
  width: 100%;
  grid-template-columns: 22px 1fr;
  align-items: center;
  gap: 10px;
  padding: 10px 11px;
  border: 0;
  border-radius: 5px;
  background: transparent;
  color: rgba(234, 243, 237, 0.68);
  font-size: 13px;
  text-align: left;
  cursor: pointer;
  transition:
    color 150ms ease,
    background-color 150ms ease;
}

.nav-item:hover {
  background: rgba(255, 255, 255, 0.055);
  color: #ffffff;
}

.nav-item.active {
  background: rgba(220, 239, 230, 0.11);
  color: #ffffff;
}

.nav-item.active::before {
  position: absolute;
  top: 8px;
  bottom: 8px;
  left: 0;
  width: 2px;
  border-radius: 2px;
  background: #8fd0b3;
  content: '';
}

.sidebar-foot {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 10px;
  margin-top: auto;
  padding: 14px 9px 2px;
  border-top: 1px solid rgba(235, 245, 239, 0.1);
}

.environment-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.environment-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #75c898;
  box-shadow: 0 0 0 3px rgba(117, 200, 152, 0.1);
}

.environment-row div {
  display: grid;
  gap: 1px;
}

.environment-row strong {
  color: rgba(239, 247, 242, 0.76);
  font-size: 11px;
  font-weight: 560;
}

.environment-row small,
.version {
  color: rgba(234, 243, 237, 0.38);
  font-size: 10px;
}

.app-frame {
  width: calc(100% - 236px);
  min-width: 0;
  margin-left: 236px;
}

.topbar {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  height: 66px;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 0 26px;
  border-bottom: 1px solid var(--line);
  background: rgba(255, 255, 255, 0.96);
  backdrop-filter: blur(10px);
}

.topbar-left,
.topbar-right {
  display: flex;
  align-items: center;
}

.topbar-left {
  gap: 12px;
}

.topbar-right {
  gap: 10px;
}

.topbar-eyebrow {
  display: block;
  color: var(--ink-500);
  font-size: 10px;
  font-weight: 600;
  line-height: 1.3;
  letter-spacing: 0.04em;
}

.topbar-title {
  display: block;
  font-size: 14px;
  font-weight: 640;
  line-height: 1.35;
}

.user-copy {
  display: grid;
  justify-items: end;
  gap: 1px;
  margin-left: 6px;
}

.user-copy strong {
  font-size: 12px;
  font-weight: 640;
}

.user-copy span {
  color: var(--ink-500);
  font-size: 10px;
}

.user-avatar {
  display: grid;
  width: 32px;
  height: 32px;
  place-items: center;
  border-radius: 50%;
  background: var(--brand-100);
  color: var(--brand-700);
  font-size: 12px;
  font-weight: 720;
}

.icon-button {
  display: grid;
  width: 34px;
  height: 34px;
  place-items: center;
  border: 1px solid var(--line);
  border-radius: 5px;
  background: #ffffff;
  color: var(--ink-700);
  cursor: pointer;
  transition:
    border-color 150ms ease,
    color 150ms ease,
    background-color 150ms ease;
}

.icon-button:hover {
  border-color: #bec9c2;
  background: #f7f9f8;
  color: var(--brand-700);
}

.icon-button:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.menu-button {
  display: none;
}

.app-main {
  min-height: calc(100vh - 66px);
  padding: 27px 28px 36px;
}

.sidebar-overlay {
  display: none;
}

@media (max-width: 980px) {
  .app-sidebar {
    transform: translateX(-100%);
    transition: transform 180ms ease;
  }

  .app-sidebar.is-open {
    transform: translateX(0);
  }

  .mobile-close {
    display: grid;
    width: 32px;
    height: 32px;
    place-items: center;
    cursor: pointer;
  }

  .app-frame {
    width: 100%;
    margin-left: 0;
  }

  .menu-button {
    display: grid;
  }

  .sidebar-overlay {
    position: fixed;
    inset: 0;
    z-index: 25;
    display: block;
    border: 0;
    background: rgba(13, 25, 20, 0.38);
  }
}

@media (max-width: 640px) {
  .topbar {
    height: 60px;
    padding: 0 14px;
  }

  .topbar-eyebrow,
  .user-copy {
    display: none;
  }

  .app-main {
    min-height: calc(100vh - 60px);
    padding: 18px 14px 28px;
  }
}
</style>
