import { defineStore } from 'pinia'
import {
  authApi,
  type CurrentUser,
} from '@/api/client'
import {
  clearToken,
  readToken,
  saveToken,
} from '@/auth/token'

interface SessionState {
  token: string
  user: CurrentUser | null
  initialized: boolean
}

export const useSessionStore = defineStore('session', {
  state: (): SessionState => ({
    token: readToken(),
    user: null,
    initialized: false,
  }),

  getters: {
    isAuthenticated: (state) => Boolean(state.token),
    primaryRole: (state) => state.user?.roles[0] || '',
  },

  actions: {
    hasPermission(permission: string): boolean {
      return this.user?.permissions.includes(permission) || false
    },

    async login(username: string, password: string): Promise<void> {
      const result = await authApi.login(username, password)
      saveToken(result.tokenValue)
      this.token = result.tokenValue
      this.user = await authApi.currentUser()
      this.initialized = true
    },

    async restore(): Promise<void> {
      if (!this.token) {
        this.initialized = true
        return
      }

      try {
        this.user = await authApi.currentUser()
      } catch (error) {
        this.clear()
        throw error
      } finally {
        this.initialized = true
      }
    },

    async logout(): Promise<void> {
      try {
        if (this.token) {
          await authApi.logout()
        }
      } finally {
        this.clear()
      }
    },

    clear(): void {
      clearToken()
      this.token = ''
      this.user = null
      this.initialized = true
    },
  },
})
