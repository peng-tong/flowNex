<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { message } from 'ant-design-vue'
import { KeyRound, RotateCcw, Save, ShieldCheck } from '@lucide/vue'
import {
  ApiError,
  rolePermissionApi,
  userManagementApi,
  type PermissionItem,
  type RoleOption,
} from '@/api/client'

const moduleLabels: Record<string, string> = {
  system: '系统管理',
  masterdata: '主数据',
  supplier: '供应商',
  purchase: '采购',
  inventory: '库存',
  order: '订单',
  fulfillment: '履约',
  operation: '审计',
}

const roleDescriptions: Record<string, string> = {
  ADMIN: '系统与主数据管理、用户与角色、采购审核、库存调整、全部业务查看',
  PURCHASER: '维护供应商，创建与提交采购单，查看采购进度',
  WAREHOUSE_OPERATOR: '采购收货与上架、订单拣货复核、填写物流并发货',
}

const roles = ref<RoleOption[]>([])
const activeRole = ref<string>('')
const permissions = ref<PermissionItem[]>([])
const selected = ref<string[]>([])
const loading = ref(false)
const saving = ref(false)
const pageError = ref('')

const activeRoleName = computed(
  () => roles.value.find((role) => role.code === activeRole.value)?.name || '',
)
const activeRoleHint = computed(() => roleDescriptions[activeRole.value] || '')

const groupedPermissions = computed(() => {
  const groups = new Map<string, PermissionItem[]>()
  for (const permission of permissions.value) {
    const prefix = permission.code.split(':')[0] || 'other'
    const bucket = groups.get(prefix) || []
    bucket.push(permission)
    groups.set(prefix, bucket)
  }
  return [...groups.entries()].map(([prefix, items]) => ({
    prefix,
    label: moduleLabels[prefix] || prefix,
    items,
  }))
})

const dirty = computed(() => {
  const current = permissions.value
    .filter((permission) => permission.granted)
    .map((permission) => permission.code)
    .sort()
  const next = [...selected.value].sort()
  return current.length !== next.length || current.some((code, index) => code !== next[index])
})

function isLocked(code: string): boolean {
  return activeRole.value === 'ADMIN' && code === 'system:manage'
}

function toggle(code: string): void {
  if (isLocked(code)) return
  selected.value = selected.value.includes(code)
    ? selected.value.filter((item) => item !== code)
    : [...selected.value, code]
}

async function loadRoles(): Promise<void> {
  roles.value = await userManagementApi.roles()
  if (!activeRole.value && roles.value.length > 0) {
    activeRole.value = roles.value[0].code
  }
}

async function loadPermissions(): Promise<void> {
  if (!activeRole.value) return
  loading.value = true
  pageError.value = ''
  try {
    const detail = await rolePermissionApi.detail(activeRole.value)
    permissions.value = detail.permissions
    selected.value = detail.permissions
      .filter((permission) => permission.granted)
      .map((permission) => permission.code)
  } catch (error) {
    pageError.value = messageOf(error)
    permissions.value = []
    selected.value = []
  } finally {
    loading.value = false
  }
}

async function switchRole(code: string): Promise<void> {
  if (code === activeRole.value) return
  if (dirty.value && !window.confirm('当前角色有未保存的修改，切换后将丢失，继续？')) {
    return
  }
  activeRole.value = code
  await loadPermissions()
}

function reset(): void {
  selected.value = permissions.value
    .filter((permission) => permission.granted)
    .map((permission) => permission.code)
}

async function save(): Promise<void> {
  if (saving.value) return
  saving.value = true
  pageError.value = ''
  try {
    const detail = await rolePermissionApi.update(activeRole.value, selected.value)
    permissions.value = detail.permissions
    selected.value = detail.permissions
      .filter((permission) => permission.granted)
      .map((permission) => permission.code)
    void message.success('权限已保存，已登录用户的下一次请求即生效')
  } catch (error) {
    pageError.value = messageOf(error)
  } finally {
    saving.value = false
  }
}

function messageOf(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 401) return '会话已失效，请重新登录'
    if (error.status === 403) return '当前账号没有维护角色权限的权限'
    return error.message
  }
  return '无法连接服务，请检查 API 与数据库状态'
}

onMounted(async () => {
  loading.value = true
  try {
    await loadRoles()
    await loadPermissions()
  } catch (error) {
    pageError.value = messageOf(error)
    loading.value = false
  }
})
</script>

<template>
  <div class="roles-page">
    <header class="page-head">
      <div>
        <div class="page-kicker">
          <ShieldCheck :size="14" />
          系统管理
        </div>
        <h1 class="page-title">角色与权限</h1>
        <p class="page-subtitle">
          权限配置保存后对已登录用户立即生效，无需重新登录。
        </p>
      </div>
      <div class="head-actions">
        <a-button :disabled="!dirty || saving" @click="reset">
          <template #icon><RotateCcw :size="15" /></template>
          重置
        </a-button>
        <a-button type="primary" :loading="saving" :disabled="!dirty" @click="save">
          <template #icon><Save :size="15" /></template>
          保存
        </a-button>
      </div>
    </header>

    <a-alert
      v-if="pageError"
      class="page-alert"
      type="error"
      show-icon
      :message="pageError"
      closable
      @close="pageError = ''"
    />

    <div class="role-layout">
      <aside class="role-list" aria-label="角色列表">
        <button
          v-for="role in roles"
          :key="role.code"
          type="button"
          class="role-item"
          :class="{ active: role.code === activeRole }"
          @click="switchRole(role.code)"
        >
          <KeyRound :size="15" />
          <span class="role-item-text">
            <strong>{{ role.name }}</strong>
            <small class="mono">{{ role.code }}</small>
          </span>
        </button>
      </aside>

      <section class="perm-surface">
        <div class="perm-head">
          <div>
            <h2>{{ activeRoleName || '权限清单' }}</h2>
            <p>{{ activeRoleHint }}</p>
          </div>
          <span class="perm-count">
            已选 {{ selected.length }} / {{ permissions.length }}
          </span>
        </div>

        <a-spin :spinning="loading">
          <div class="perm-groups">
            <div v-for="group in groupedPermissions" :key="group.prefix" class="perm-group">
              <div class="perm-group-title">{{ group.label }}</div>
              <label
                v-for="permission in group.items"
                :key="permission.code"
                class="perm-row"
                :class="{ locked: isLocked(permission.code) }"
              >
                <a-checkbox
                  :checked="selected.includes(permission.code)"
                  :disabled="isLocked(permission.code) || loading"
                  @change="toggle(permission.code)"
                />
                <span class="perm-text">
                  <strong>{{ permission.description }}</strong>
                  <small class="mono">{{ permission.code }}</small>
                </span>
              </label>
            </div>
          </div>
        </a-spin>

        <p v-if="activeRole === 'ADMIN'" class="perm-note">
          管理员角色的 system:manage 用于进入本页面，已锁定，避免配置后无法再维护权限。
        </p>
      </section>
    </div>
  </div>
</template>

<style scoped>
.roles-page {
  width: min(100%, 1480px);
  margin: 0 auto;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 22px;
}

.page-kicker {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 6px;
  color: var(--brand-700);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.08em;
}

.page-alert {
  margin-bottom: 16px;
}

.head-actions {
  display: flex;
  gap: 9px;
}

.role-layout {
  display: grid;
  grid-template-columns: 232px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.role-list {
  display: grid;
  gap: 4px;
  padding: 8px;
  border: 1px solid var(--line);
  border-radius: 7px;
  background: var(--surface);
}

.role-item {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 10px 11px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--ink-700);
  cursor: pointer;
  text-align: left;
}

.role-item:hover {
  background: var(--surface-muted, #f5f6f8);
}

.role-item.active {
  background: var(--brand-100);
  color: var(--brand-800);
}

.role-item-text {
  display: grid;
  min-width: 0;
  gap: 1px;
}

.role-item strong {
  font-size: 13px;
  font-weight: 600;
}

.role-item small {
  color: var(--ink-500);
  font-size: 11px;
}

.perm-surface {
  border: 1px solid var(--line);
  border-radius: 7px;
  background: var(--surface);
}

.perm-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 18px;
  border-bottom: 1px solid var(--line);
}

.perm-head h2 {
  margin: 0 0 4px;
  color: var(--ink-900);
  font-size: 15px;
  font-weight: 650;
}

.perm-head p {
  margin: 0;
  color: var(--ink-500);
  font-size: 12px;
}

.perm-count {
  flex: 0 0 auto;
  color: var(--ink-500);
  font-size: 12px;
}

.perm-groups {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
  gap: 4px 26px;
  padding: 14px 18px 18px;
}

.perm-group {
  padding: 8px 0 4px;
  min-width: 0;
}

.perm-group-title {
  margin-bottom: 6px;
  color: var(--ink-500);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.06em;
}

.perm-row {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  padding: 6px 6px 6px 2px;
  border-radius: 5px;
  cursor: pointer;
}

.perm-row:hover {
  background: var(--surface-muted, #f7f8fa);
}

.perm-row.locked {
  cursor: not-allowed;
}

.perm-text {
  display: grid;
  min-width: 0;
  gap: 1px;
}

.perm-text strong {
  color: var(--ink-800);
  font-size: 12.5px;
  font-weight: 500;
}

.perm-text small {
  color: var(--ink-500);
  font-size: 11px;
}

.perm-note {
  margin: 0;
  padding: 12px 18px 16px;
  border-top: 1px solid var(--line);
  color: var(--ink-500);
  font-size: 12px;
}

@media (max-width: 900px) {
  .role-layout {
    grid-template-columns: 1fr;
  }

  .role-list {
    grid-auto-flow: column;
    grid-auto-columns: minmax(160px, 1fr);
    overflow-x: auto;
  }
}

@media (max-width: 640px) {
  .page-head {
    display: grid;
  }

  .head-actions {
    width: 100%;
  }

  .head-actions > * {
    flex: 1;
  }
}
</style>
