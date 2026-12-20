<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message, Modal } from 'ant-design-vue'
import type { FormInstance } from 'ant-design-vue'
import { KeyRound, Layers, Plus, RotateCcw, Save, Trash2 } from '@lucide/vue'
import {
  ApiError,
  rbacApi,
  type ResourceItem,
  type RoleOption,
} from '@/api/client'

type TabKey = 'roles' | 'resources' | 'grants'

interface ResourceRow extends ResourceItem {
  level: number
}

const activeTab = ref<TabKey>('roles')
const roles = ref<RoleOption[]>([])
const resources = ref<ResourceItem[]>([])
const roleResources = ref<ResourceItem[]>([])
const selectedRole = ref<string>('')
const granted = ref<string[]>([])
const loading = ref(false)
const saving = ref(false)
const pageError = ref('')
const roleModalOpen = ref(false)
const roleModalMode = ref<'create' | 'rename'>('create')
const roleSaving = ref(false)
const roleFormRef = ref<FormInstance>()

const roleForm = reactive({
  code: '',
  name: '',
})

const roleFormRules = {
  code: [
    { required: true, message: '请输入角色编码', trigger: 'blur' },
    {
      pattern: /^[A-Z][A-Z0-9_]{2,31}$/,
      message: '3-32 位大写字母、数字或下划线，且以字母开头',
      trigger: 'blur',
    },
  ],
  name: [
    { required: true, message: '请输入角色名称', trigger: 'blur' },
    { max: 100, message: '名称不能超过 100 个字符', trigger: 'blur' },
  ],
}

const menus = computed(() =>
  resources.value
    .filter((resource) => resource.type === 'MENU')
    .sort((left, right) => left.sortNo - right.sortNo),
)

const resourceRows = computed<ResourceRow[]>(() => {
  const rows: ResourceRow[] = []
  for (const menu of menus.value) {
    rows.push({ ...menu, level: 0 })
    for (const action of resources.value.filter(
      (resource) => resource.parentCode === menu.code,
    )) {
      rows.push({ ...action, level: 1 })
    }
  }
  return rows
})

const grantGroups = computed(() =>
  menus.value.map((menu) => ({
    menu,
    actions: roleResources.value.filter(
      (resource) => resource.parentCode === menu.code,
    ),
  })),
)

const activeRole = computed(
  () => roles.value.find((role) => role.code === selectedRole.value) || null,
)

const dirty = computed(() => {
  const original = roleResources.value
    .filter((resource) => resource.granted)
    .map((resource) => resource.code)
    .sort()
  const next = [...granted.value].sort()
  return (
    original.length !== next.length ||
    original.some((code, index) => code !== next[index])
  )
})

const resourceColumns = [
  { title: '名称', key: 'name', width: 260 },
  { title: '编码', key: 'code', width: 220 },
  { title: '类型', key: 'type', width: 100 },
  { title: '路由', key: 'routePath', width: 160 },
  { title: '说明', key: 'description' },
]

const roleColumns = [
  { title: '角色', key: 'role', width: 240 },
  { title: '编码', key: 'code', width: 220 },
  { title: '用户数', key: 'userCount', width: 100 },
  { title: '资源数', key: 'resourceCount', width: 100 },
  { title: '', key: 'action', width: 170, align: 'right' as const },
]

function isLocked(code: string): boolean {
  return selectedRole.value === 'ADMIN' && code === 'system:manage'
}

async function loadRoles(): Promise<void> {
  roles.value = await rbacApi.roles()
  if (!selectedRole.value && roles.value.length > 0) {
    selectedRole.value = roles.value[0].code
  }
}

async function loadResources(): Promise<void> {
  resources.value = await rbacApi.resources()
}

async function loadRoleResources(): Promise<void> {
  if (!selectedRole.value) return
  roleResources.value = (await rbacApi.roleResources(selectedRole.value)).resources
  granted.value = roleResources.value
    .filter((resource) => resource.granted)
    .map((resource) => resource.code)
}

async function bootstrap(): Promise<void> {
  loading.value = true
  pageError.value = ''
  try {
    await Promise.all([loadRoles(), loadResources()])
    await loadRoleResources()
  } catch (error) {
    pageError.value = messageOf(error)
  } finally {
    loading.value = false
  }
}

async function switchRole(code: string): Promise<void> {
  if (code === selectedRole.value) return
  if (dirty.value && !window.confirm('当前角色有未保存的授权修改，切换后将丢失，继续？')) {
    return
  }
  selectedRole.value = code
  loading.value = true
  try {
    await loadRoleResources()
  } catch (error) {
    pageError.value = messageOf(error)
  } finally {
    loading.value = false
  }
}

function toggle(code: string): void {
  if (isLocked(code)) return
  granted.value = granted.value.includes(code)
    ? granted.value.filter((item) => item !== code)
    : [...granted.value, code]
}

function toggleMenu(menuCode: string): void {
  const actions = roleResources.value
    .filter((resource) => resource.parentCode === menuCode)
    .map((resource) => resource.code)
  const group = [menuCode, ...actions]
  const allSelected = group.every((code) => granted.value.includes(code))
  granted.value = allSelected
    ? granted.value.filter((code) => !group.includes(code))
    : [...new Set([...granted.value, ...group])]
}

function isMenuChecked(menuCode: string): boolean {
  const actions = roleResources.value
    .filter((resource) => resource.parentCode === menuCode)
    .map((resource) => resource.code)
  return [menuCode, ...actions].every((code) => granted.value.includes(code))
}

function resetGrants(): void {
  granted.value = roleResources.value
    .filter((resource) => resource.granted)
    .map((resource) => resource.code)
}

async function saveGrants(): Promise<void> {
  if (saving.value) return
  saving.value = true
  pageError.value = ''
  try {
    const detail = await rbacApi.updateRoleResources(selectedRole.value, granted.value)
    roleResources.value = detail.resources
    granted.value = detail.resources
      .filter((resource) => resource.granted)
      .map((resource) => resource.code)
    await loadRoles()
    void message.success('授权已保存，已登录用户的下一次请求即生效')
  } catch (error) {
    pageError.value = messageOf(error)
  } finally {
    saving.value = false
  }
}

function openCreateRole(): void {
  roleModalMode.value = 'create'
  roleForm.code = ''
  roleForm.name = ''
  pageError.value = ''
  roleModalOpen.value = true
}

function openRenameRole(role: RoleOption): void {
  roleModalMode.value = 'rename'
  roleForm.code = role.code
  roleForm.name = role.name
  pageError.value = ''
  roleModalOpen.value = true
}

async function submitRole(): Promise<void> {
  if (roleSaving.value) return
  if (roleModalMode.value === 'create') {
    try {
      await roleFormRef.value?.validateFields(['code', 'name'])
    } catch {
      return
    }
  } else {
    try {
      await roleFormRef.value?.validateFields(['name'])
    } catch {
      return
    }
  }

  roleSaving.value = true
  pageError.value = ''
  try {
    if (roleModalMode.value === 'create') {
      await rbacApi.createRole({
        code: roleForm.code.trim().toUpperCase(),
        name: roleForm.name.trim(),
      })
      void message.success('角色已创建，请到权限页配置资源')
    } else {
      await rbacApi.renameRole(roleForm.code, roleForm.name.trim())
    }
    roleModalOpen.value = false
    await loadRoles()
    if (roleModalMode.value === 'create') {
      selectedRole.value = roleForm.code.trim().toUpperCase()
      await loadRoleResources()
    } else {
      await loadRoleResources()
    }
  } catch (error) {
    pageError.value = messageOf(error)
  } finally {
    roleSaving.value = false
  }
}

function confirmDeleteRole(role: RoleOption): void {
  Modal.confirm({
    title: `删除角色「${role.name}」`,
    content: '删除后不可恢复，已分配给该角色的用户会立即失去对应权限。',
    okText: '删除',
    okType: 'danger',
    cancelText: '取消',
    async onOk() {
      try {
        await rbacApi.deleteRole(role.code)
        void message.success('角色已删除')
        if (selectedRole.value === role.code) {
          selectedRole.value = ''
        }
        await loadRoles()
        await loadRoleResources()
      } catch (error) {
        pageError.value = messageOf(error)
      }
    },
  })
}

function messageOf(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 401) return '会话已失效，请重新登录'
    if (error.status === 403) return '当前账号没有维护角色与权限的权限'
    return error.message
  }
  return '无法连接服务，请检查 API 与数据库状态'
}

onMounted(() => {
  void bootstrap()
})
</script>

<template>
  <div class="rbac-page">
    <header class="page-head">
      <div>
        <div class="page-kicker">
          <KeyRound :size="14" />
          系统管理
        </div>
        <h1 class="page-title">角色与权限</h1>
        <p class="page-subtitle">
          资源是系统内置的菜单与操作，角色可增删，权限就是角色拥有的资源集合。
        </p>
      </div>
      <a-button
        v-if="activeTab === 'roles'"
        type="primary"
        @click="openCreateRole"
      >
        <template #icon><Plus :size="16" /></template>
        新建角色
      </a-button>
      <div v-else-if="activeTab === 'grants'" class="head-actions">
        <a-button :disabled="!dirty || saving" @click="resetGrants">
          <template #icon><RotateCcw :size="15" /></template>
          重置
        </a-button>
        <a-button type="primary" :loading="saving" :disabled="!dirty" @click="saveGrants">
          <template #icon><Save :size="15" /></template>
          保存授权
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

    <a-tabs v-model:activeKey="activeTab" class="rbac-tabs">
      <a-tab-pane key="roles" tab="角色">
        <section class="surface">
          <a-table
            :columns="roleColumns"
            :data-source="roles"
            :loading="loading"
            :pagination="false"
            row-key="code"
            size="middle"
            :scroll="{ x: 820 }"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'role'">
                <div class="role-cell">
                  <KeyRound :size="15" />
                  <strong>{{ record.name }}</strong>
                </div>
              </template>
              <template v-else-if="column.key === 'code'">
                <span class="mono">{{ record.code }}</span>
              </template>
              <template v-else-if="column.key === 'userCount'">
                {{ record.userCount ?? 0 }}
              </template>
              <template v-else-if="column.key === 'resourceCount'">
                {{ record.resourceCount ?? 0 }}
              </template>
              <template v-else-if="column.key === 'action'">
                <a-button type="link" size="small" @click="openRenameRole(record)">
                  重命名
                </a-button>
                <a-tooltip
                  :title="record.code === 'ADMIN' ? '管理员角色不允许删除' : ''"
                >
                  <a-button
                    type="link"
                    size="small"
                    danger
                    :disabled="record.code === 'ADMIN'"
                    @click="confirmDeleteRole(record)"
                  >
                    删除
                  </a-button>
                </a-tooltip>
              </template>
            </template>
          </a-table>
        </section>
      </a-tab-pane>

      <a-tab-pane key="resources" tab="资源">
        <section class="surface">
          <div class="surface-note">
            <Layers :size="15" />
            资源由系统内置，菜单决定页面入口，操作决定接口权限，页面不提供增删改。
          </div>
          <a-table
            :columns="resourceColumns"
            :data-source="resourceRows"
            :loading="loading"
            :pagination="false"
            row-key="code"
            size="middle"
            :scroll="{ x: 900 }"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'name'">
                <span :class="['resource-name', { child: record.level > 0 }]">
                  {{ record.name }}
                </span>
              </template>
              <template v-else-if="column.key === 'code'">
                <span class="mono">{{ record.code }}</span>
              </template>
              <template v-else-if="column.key === 'type'">
                <a-tag :color="record.type === 'MENU' ? 'blue' : 'default'">
                  {{ record.type === 'MENU' ? '菜单' : '操作' }}
                </a-tag>
              </template>
              <template v-else-if="column.key === 'routePath'">
                <span class="mono">{{ record.routePath || '-' }}</span>
              </template>
              <template v-else-if="column.key === 'description'">
                {{ record.description }}
              </template>
            </template>
          </a-table>
        </section>
      </a-tab-pane>

      <a-tab-pane key="grants" tab="权限">
        <section class="surface">
          <div class="grant-toolbar">
            <div class="role-picker">
              <span class="picker-label">角色</span>
              <a-select
                :value="selectedRole"
                class="picker-select"
                :options="roles.map((role) => ({ label: role.name, value: role.code }))"
                @change="switchRole"
              />
            </div>
            <span class="picker-hint">
              已选 {{ granted.length }} / {{ roleResources.length }} 项，勾选菜单会同时授予其下全部操作
            </span>
          </div>

          <a-spin :spinning="loading">
            <div class="grant-groups">
              <div v-for="group in grantGroups" :key="group.menu.code" class="grant-group">
                <label class="grant-menu">
                  <a-checkbox
                    :checked="isMenuChecked(group.menu.code)"
                    @change="toggleMenu(group.menu.code)"
                  />
                  <span class="grant-menu-text">
                    <strong>{{ group.menu.name }}</strong>
                    <small class="mono">{{ group.menu.code }}</small>
                  </span>
                </label>
                <label
                  v-for="action in group.actions"
                  :key="action.code"
                  class="grant-action"
                  :class="{ locked: isLocked(action.code) }"
                >
                  <a-checkbox
                    :checked="granted.includes(action.code)"
                    :disabled="isLocked(action.code)"
                    @change="toggle(action.code)"
                  />
                  <span class="grant-action-text">
                    <strong>{{ action.name }}</strong>
                    <small class="mono">{{ action.code }}</small>
                  </span>
                </label>
              </div>
            </div>
          </a-spin>

          <p v-if="selectedRole === 'ADMIN'" class="surface-note">
            管理员角色的 system:manage 已锁定，避免误配置后无法再进入本页面。
          </p>
        </section>
      </a-tab-pane>
    </a-tabs>

    <a-modal
      v-model:open="roleModalOpen"
      :title="roleModalMode === 'create' ? '新建角色' : '重命名角色'"
      :confirm-loading="roleSaving"
      ok-text="保存"
      cancel-text="取消"
      destroy-on-close
      @ok="submitRole"
    >
      <a-form ref="roleFormRef" layout="vertical" :model="roleForm" :rules="roleFormRules">
        <a-form-item label="角色编码" name="code">
          <a-input
            v-model:value="roleForm.code"
            :disabled="roleModalMode === 'rename'"
            placeholder="例如 AFTER_SALES"
          />
        </a-form-item>
        <a-form-item label="角色名称" name="name">
          <a-input v-model:value="roleForm.name" placeholder="例如 售后专员" />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<style scoped>
.rbac-page {
  width: min(100%, 1480px);
  margin: 0 auto;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 18px;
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

.surface {
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: 7px;
  background: var(--surface);
}

.surface-note {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 18px;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
  color: var(--ink-500);
  font-size: 12px;
}

.role-cell {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--ink-900);
}

.resource-name {
  color: var(--ink-900);
  font-weight: 600;
}

.resource-name.child {
  display: inline-block;
  padding-left: 18px;
  color: var(--ink-700);
  font-weight: 400;
}

.grant-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 18px;
  border-bottom: 1px solid var(--line);
}

.role-picker {
  display: flex;
  align-items: center;
  gap: 9px;
}

.picker-label {
  color: var(--ink-500);
  font-size: 12px;
}

.picker-select {
  width: 200px;
}

.picker-hint {
  color: var(--ink-500);
  font-size: 12px;
}

.grant-groups {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(340px, 1fr));
  gap: 2px 26px;
  padding: 14px 18px 18px;
}

.grant-group {
  padding: 6px 0 10px;
  min-width: 0;
}

.grant-menu {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 7px 6px;
  border-radius: 5px;
  cursor: pointer;
}

.grant-menu:hover {
  background: var(--surface-muted, #f5f6f8);
}

.grant-menu-text,
.grant-action-text {
  display: grid;
  min-width: 0;
  gap: 1px;
}

.grant-menu-text strong {
  color: var(--ink-900);
  font-size: 13px;
  font-weight: 650;
}

.grant-menu-text small,
.grant-action-text small {
  color: var(--ink-500);
  font-size: 11px;
}

.grant-action {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  padding: 5px 6px 5px 28px;
  border-radius: 5px;
  cursor: pointer;
}

.grant-action:hover {
  background: var(--surface-muted, #f7f8fa);
}

.grant-action.locked {
  cursor: not-allowed;
}

.grant-action-text strong {
  color: var(--ink-700);
  font-size: 12.5px;
  font-weight: 500;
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

  .picker-select {
    width: 100%;
  }
}
</style>
