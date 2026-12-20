import { readToken } from '@/auth/token'

const API_BASE = import.meta.env.VITE_API_BASE || '/api/v1'

export interface ApiEnvelope<T> {
  data: T
}

export interface FieldErrorItem {
  field: string
  message: string
}

interface ApiErrorBody {
  code?: string
  message?: string
  fieldErrors?: FieldErrorItem[]
  traceId?: string
}

export interface LoginResult {
  tokenName: string
  tokenValue: string
  expiresIn: number
}

export interface CurrentUser {
  id: string
  username: string
  displayName: string
  roles: string[]
  permissions: string[]
}

export interface SystemStatus {
  status: 'UP' | 'DEGRADED'
  components: Record<string, string>
  checkedAt: string
}

export type UserStatus = 'ACTIVE' | 'INACTIVE'

export interface ManagedUser {
  id: string
  username: string
  displayName: string
  status: UserStatus
  roles: string[]
}

export interface UserPage {
  items: ManagedUser[]
  total: number
  page: number
  pageSize: number
}

export interface RoleOption {
  id: string
  code: string
  name: string
  userCount?: number
  resourceCount?: number
}

export interface OperationLogEntry {
  id: string
  createdAt: string
  traceId: string | null
  userId: string | null
  username: string | null
  resource: string
  action: string
  resourceNo: string | null
  result: 'SUCCEEDED' | 'FAILED'
  clientIp: string | null
  detail: string | null
}

export interface OperationLogPage {
  items: OperationLogEntry[]
  total: number
  page: number
  pageSize: number
}

export interface ResourceItem {
  code: string
  name: string
  description: string
  type: 'MENU' | 'ACTION'
  parentCode: string | null
  routePath: string | null
  sortNo: number
  granted: boolean
}

export interface RoleResourceDetail {
  roleCode: string
  roleName: string
  resources: ResourceItem[]
}

export interface CreateUserPayload {
  username: string
  displayName: string
  password: string
  roleCodes: string[]
}

export interface UpdateUserPayload {
  displayName: string
  status: UserStatus
  roleCodes: string[]
  password?: string
}

export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly traceId?: string
  readonly fieldErrors: FieldErrorItem[]

  constructor(status: number, body: ApiErrorBody) {
    super(body.message || '请求失败')
    this.name = 'ApiError'
    this.status = status
    this.code = body.code || 'REQUEST_FAILED'
    this.traceId = body.traceId
    this.fieldErrors = body.fieldErrors || []
  }
}

async function rawRequest<T>(
  path: string,
  init: RequestInit = {},
  authenticated = true,
): Promise<T> {
  const headers = new Headers(init.headers)

  if (init.body && !(init.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json')
  }

  if (authenticated) {
    const token = readToken()
    if (token) {
      headers.set('Authorization', `Bearer ${token}`)
    }
  }

  const response = await fetch(`${API_BASE}${path}`, {
    ...init,
    headers,
  })
  const text = await response.text()
  const body = text ? JSON.parse(text) : null

  if (!response.ok) {
    throw new ApiError(response.status, body || {})
  }

  return body as T
}

export async function apiRequest<T>(
  path: string,
  init: RequestInit = {},
  authenticated = true,
): Promise<T> {
  const response = await rawRequest<ApiEnvelope<T>>(path, init, authenticated)
  return response.data
}

export const authApi = {
  async login(username: string, password: string): Promise<LoginResult> {
    return apiRequest<LoginResult>(
      '/auth/login',
      {
        method: 'POST',
        body: JSON.stringify({ username, password }),
      },
      false,
    )
  },

  async currentUser(): Promise<CurrentUser> {
    return apiRequest<CurrentUser>('/auth/me')
  },

  async logout(): Promise<void> {
    await apiRequest<string>('/auth/logout', { method: 'POST' })
  },
}

export const systemApi = {
  status(): Promise<SystemStatus> {
    return rawRequest<SystemStatus>('/system/status', {}, false)
  },
}

export const userManagementApi = {
  async list(params: {
    keyword?: string
    status?: string
    page: number
    pageSize: number
  }): Promise<UserPage> {
    const query = new URLSearchParams({
      page: String(params.page),
      pageSize: String(params.pageSize),
    })
    if (params.keyword) query.set('keyword', params.keyword)
    if (params.status) query.set('status', params.status)

    return apiRequest<UserPage>(`/users?${query}`)
  },

  async create(payload: CreateUserPayload): Promise<ManagedUser> {
    return apiRequest<ManagedUser>('/users', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },

  async update(id: string, payload: UpdateUserPayload): Promise<ManagedUser> {
    return apiRequest<ManagedUser>(`/users/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    })
  },

}

export const auditLogApi = {
  async list(params: {
    keyword?: string
    resource?: string
    result?: string
    from?: string
    to?: string
    page: number
    pageSize: number
  }): Promise<OperationLogPage> {
    const query = new URLSearchParams({
      page: String(params.page),
      pageSize: String(params.pageSize),
    })
    if (params.keyword) query.set('keyword', params.keyword)
    if (params.resource) query.set('resource', params.resource)
    if (params.result) query.set('result', params.result)
    if (params.from) query.set('from', params.from)
    if (params.to) query.set('to', params.to)

    return apiRequest<OperationLogPage>(`/operation-logs?${query}`)
  },
}

export const rbacApi = {
  resources(): Promise<ResourceItem[]> {
    return apiRequest<ResourceItem[]>('/resources')
  },

  roles(): Promise<RoleOption[]> {
    return apiRequest<RoleOption[]>('/roles')
  },

  createRole(payload: { code: string; name: string }): Promise<RoleOption> {
    return apiRequest<RoleOption>('/roles', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },

  renameRole(code: string, name: string): Promise<RoleOption> {
    return apiRequest<RoleOption>(`/roles/${code}`, {
      method: 'PUT',
      body: JSON.stringify({ name }),
    })
  },

  deleteRole(code: string): Promise<string> {
    return apiRequest<string>(`/roles/${code}`, { method: 'DELETE' })
  },

  roleResources(code: string): Promise<RoleResourceDetail> {
    return apiRequest<RoleResourceDetail>(`/roles/${code}/resources`)
  },

  updateRoleResources(
    code: string,
    resourceCodes: string[],
  ): Promise<RoleResourceDetail> {
    return apiRequest<RoleResourceDetail>(`/roles/${code}/resources`, {
      method: 'PUT',
      body: JSON.stringify({ resourceCodes }),
    })
  },
}
