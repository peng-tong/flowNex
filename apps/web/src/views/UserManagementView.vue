<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import type { FormInstance, TablePaginationConfig } from 'ant-design-vue'
import { Plus, RefreshCw, Search, ShieldCheck, UserRound } from '@lucide/vue'
import {
  ApiError,
  type ManagedUser,
  type RoleOption,
  type UpdateUserPayload,
  type UserStatus,
  rbacApi,
  userManagementApi,
} from '@/api/client'

const tableColumns = [
  { title: '用户', key: 'user', width: 250 },
  { title: '角色', key: 'roles', width: 240 },
  { title: '状态', key: 'status', width: 110 },
  { title: '操作', key: 'action', width: 90, align: 'right' as const },
]

const users = ref<ManagedUser[]>([])
const roles = ref<RoleOption[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(20)
const keyword = ref('')
const statusFilter = ref<string | undefined>()
const loading = ref(false)
const pageError = ref('')
const drawerOpen = ref(false)
const saving = ref(false)
const editingUser = ref<ManagedUser | null>(null)
const formRef = ref<FormInstance>()

const form = reactive({
  username: '',
  displayName: '',
  password: '',
  roleCodes: [] as string[],
  status: 'ACTIVE' as UserStatus,
})

const roleLabels = computed(
  () => new Map(roles.value.map((role) => [role.code, role.name])),
)
const roleSelectOptions = computed(() =>
  roles.value.map((role) => ({
    label: role.name,
    value: role.code,
  })),
)
const pagination = computed<TablePaginationConfig>(() => ({
  current: page.value,
  pageSize: pageSize.value,
  total: total.value,
  showSizeChanger: true,
  pageSizeOptions: ['10', '20', '50'],
  showTotal: (count) => `共 ${count} 个用户`,
}))

const formRules = {
  username: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    {
      pattern: /^[A-Za-z0-9][A-Za-z0-9._-]{2,63}$/,
      message: '账号需为 3-64 位字母、数字、点、下划线或短横线',
      trigger: 'blur',
    },
  ],
  displayName: [
    { required: true, message: '请输入显示名称', trigger: 'blur' },
    { max: 100, message: '显示名称不能超过 100 个字符', trigger: 'blur' },
  ],
  password: [
    {
      validator: (_rule: unknown, value: string) => {
        if (!editingUser.value && !value) {
          return Promise.reject(new Error('请输入初始密码'))
        }
        if (value && value.length < 8) {
          return Promise.reject(new Error('密码至少需要 8 个字符'))
        }
        if (value && value.length > 72) {
          return Promise.reject(new Error('密码不能超过 72 个字符'))
        }
        return Promise.resolve()
      },
      trigger: 'blur',
    },
  ],
  roleCodes: [
    {
      required: true,
      type: 'array' as const,
      min: 1,
      message: '至少分配一个角色',
      trigger: 'change',
    },
  ],
}

async function loadUsers(): Promise<void> {
  loading.value = true
  pageError.value = ''
  try {
    const result = await userManagementApi.list({
      keyword: keyword.value.trim(),
      status: statusFilter.value,
      page: page.value,
      pageSize: pageSize.value,
    })
    users.value = result.items
    total.value = result.total
  } catch (error) {
    pageError.value = messageOf(error)
  } finally {
    loading.value = false
  }
}

async function loadRoles(): Promise<void> {
  try {
    roles.value = await rbacApi.roles()
  } catch (error) {
    pageError.value = messageOf(error)
  }
}

function search(): void {
  page.value = 1
  void loadUsers()
}

function resetFilters(): void {
  keyword.value = ''
  statusFilter.value = undefined
  page.value = 1
  void loadUsers()
}

function handleTableChange(next: TablePaginationConfig): void {
  page.value = next.current || 1
  pageSize.value = next.pageSize || 20
  void loadUsers()
}

function openCreate(): void {
  editingUser.value = null
  form.username = ''
  form.displayName = ''
  form.password = ''
  form.roleCodes = []
  form.status = 'ACTIVE'
  pageError.value = ''
  drawerOpen.value = true
}

function openEdit(user: ManagedUser): void {
  editingUser.value = user
  form.username = user.username
  form.displayName = user.displayName
  form.password = ''
  form.roleCodes = [...user.roles]
  form.status = user.status
  pageError.value = ''
  drawerOpen.value = true
}

async function saveUser(): Promise<void> {
  if (saving.value) return
  pageError.value = ''

  try {
    await formRef.value?.validate()
  } catch {
    return
  }

  saving.value = true
  try {
    if (editingUser.value) {
      const payload: UpdateUserPayload = {
        displayName: form.displayName.trim(),
        status: form.status,
        roleCodes: form.roleCodes,
      }
      if (form.password) payload.password = form.password
      await userManagementApi.update(editingUser.value.id, payload)
    } else {
      await userManagementApi.create({
        username: form.username.trim(),
        displayName: form.displayName.trim(),
        password: form.password,
        roleCodes: form.roleCodes,
      })
    }
    drawerOpen.value = false
    await loadUsers()
  } catch (error) {
    pageError.value = messageOf(error)
  } finally {
    saving.value = false
  }
}

function messageOf(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 401) return '会话已失效，请重新登录'
    return error.message
  }
  return '无法连接服务，请检查 API 与数据库状态'
}

function roleName(code: string): string {
  return roleLabels.value.get(code) || code
}

onMounted(() => {
  void Promise.all([loadUsers(), loadRoles()])
})
</script>

<template>
  <div class="users-page">
    <header class="page-head">
      <div>
        <div class="page-kicker">
          <ShieldCheck :size="14" />
          系统管理
        </div>
        <h1 class="page-title">用户与角色</h1>
        <p class="page-subtitle">
          管理后台账号、启停状态和基础角色权限。角色权限同时由服务端校验。
        </p>
      </div>
      <a-button type="primary" @click="openCreate">
        <template #icon><Plus :size="16" /></template>
        新建用户
      </a-button>
    </header>

    <a-alert
      v-if="pageError && !drawerOpen"
      class="page-alert"
      type="error"
      show-icon
      :message="pageError"
      closable
      @close="pageError = ''"
    />

    <section class="users-surface">
      <div class="toolbar">
        <div class="toolbar-search">
          <a-input
            v-model:value="keyword"
            allow-clear
            placeholder="搜索账号或显示名称"
            @press-enter="search"
          >
            <template #prefix><Search :size="15" /></template>
          </a-input>
          <a-select
            v-model:value="statusFilter"
            allow-clear
            placeholder="全部状态"
            class="status-filter"
            :options="[
              { label: '启用', value: 'ACTIVE' },
              { label: '停用', value: 'INACTIVE' },
            ]"
          />
          <a-button @click="search">查询</a-button>
          <a-button @click="resetFilters">重置</a-button>
        </div>
        <a-tooltip title="刷新用户列表">
          <a-button aria-label="刷新用户列表" :loading="loading" @click="loadUsers">
            <template #icon><RefreshCw :size="15" /></template>
          </a-button>
        </a-tooltip>
      </div>

      <a-table
        :columns="tableColumns"
        :data-source="users"
        :loading="loading"
        :pagination="pagination"
        :scroll="{ x: 760 }"
        row-key="id"
        size="middle"
        @change="handleTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'user'">
            <div class="user-cell">
              <span class="user-avatar">
                {{ record.displayName.slice(0, 1).toUpperCase() }}
              </span>
              <div>
                <strong>{{ record.displayName }}</strong>
                <span class="mono">{{ record.username }}</span>
              </div>
            </div>
          </template>
          <template v-else-if="column.key === 'roles'">
            <div class="role-list">
              <a-tag v-for="role in record.roles" :key="role" color="green">
                {{ roleName(role) }}
              </a-tag>
            </div>
          </template>
          <template v-else-if="column.key === 'status'">
            <a-tag :color="record.status === 'ACTIVE' ? 'success' : 'default'">
              {{ record.status === 'ACTIVE' ? '启用' : '停用' }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'action'">
            <a-button type="link" size="small" @click="openEdit(record)">
              编辑
            </a-button>
          </template>
        </template>
        <template #emptyText>
          <div class="empty-state">
            <UserRound :size="22" />
            <span>没有符合条件的用户</span>
          </div>
        </template>
      </a-table>
    </section>

    <a-drawer
      v-model:open="drawerOpen"
      :title="editingUser ? '编辑用户' : '新建用户'"
      width="min(420px, 100vw)"
      destroy-on-close
    >
      <a-alert
        v-if="pageError"
        class="drawer-alert"
        type="error"
        show-icon
        :message="pageError"
      />

      <a-form
        ref="formRef"
        layout="vertical"
        :model="form"
        :rules="formRules"
      >
        <a-form-item label="账号" name="username">
          <a-input
            v-model:value="form.username"
            :disabled="Boolean(editingUser)"
            autocomplete="off"
            placeholder="例如 buyer01"
          />
        </a-form-item>

        <a-form-item label="显示名称" name="displayName">
          <a-input
            v-model:value="form.displayName"
            autocomplete="off"
            placeholder="例如 采购员一号"
          />
        </a-form-item>

        <a-form-item
          :label="editingUser ? '重置密码' : '初始密码'"
          name="password"
        >
          <a-input-password
            v-model:value="form.password"
            autocomplete="new-password"
            :placeholder="editingUser ? '留空则不修改密码' : '至少 8 个字符'"
          />
        </a-form-item>

        <a-form-item label="角色" name="roleCodes">
          <a-select
            v-model:value="form.roleCodes"
            mode="multiple"
            :options="roleSelectOptions"
            placeholder="选择一个或多个角色"
          />
        </a-form-item>

        <a-form-item v-if="editingUser" label="账号状态" name="status">
          <a-select
            v-model:value="form.status"
            :options="[
              { label: '启用', value: 'ACTIVE' },
              { label: '停用', value: 'INACTIVE' },
            ]"
          />
        </a-form-item>
      </a-form>

      <div class="drawer-actions">
        <a-button @click="drawerOpen = false">取消</a-button>
        <a-button type="primary" :loading="saving" @click="saveUser">
          {{ editingUser ? '保存修改' : '创建用户' }}
        </a-button>
      </div>
    </a-drawer>
  </div>
</template>

<style scoped>
.users-page {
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

.page-alert,
.drawer-alert {
  margin-bottom: 16px;
}

.users-surface {
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: 7px;
  background: var(--surface);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 16px 18px;
  border-bottom: 1px solid var(--line);
}

.toolbar-search {
  display: flex;
  width: min(100%, 650px);
  align-items: center;
  gap: 8px;
}

.toolbar-search :deep(.ant-input-affix-wrapper) {
  max-width: 260px;
}

.status-filter {
  width: 124px;
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 11px;
}

.user-avatar {
  display: grid;
  width: 34px;
  height: 34px;
  flex: 0 0 auto;
  place-items: center;
  border-radius: 50%;
  background: var(--brand-100);
  color: var(--brand-800);
  font-size: 12px;
  font-weight: 750;
}

.user-cell > div {
  display: grid;
  min-width: 0;
  gap: 1px;
}

.user-cell strong {
  overflow: hidden;
  color: var(--ink-900);
  font-size: 13px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-cell span:last-child {
  overflow: hidden;
  color: var(--ink-500);
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.role-list {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.empty-state {
  display: grid;
  place-items: center;
  gap: 8px;
  padding: 34px 0;
  color: var(--ink-500);
  font-size: 12px;
}

.drawer-actions {
  display: flex;
  justify-content: flex-end;
  gap: 9px;
  margin-top: 28px;
  padding-top: 16px;
  border-top: 1px solid var(--line);
}

@media (max-width: 820px) {
  .toolbar {
    align-items: stretch;
    flex-direction: column;
  }

  .toolbar-search {
    width: 100%;
    flex-wrap: wrap;
  }
}

@media (max-width: 640px) {
  .page-head {
    display: grid;
  }

  .page-head > :last-child {
    width: 100%;
  }

  .toolbar-search :deep(.ant-input-affix-wrapper) {
    max-width: none;
    flex: 1 1 150px;
  }

  .status-filter {
    width: 112px;
  }
}
</style>
