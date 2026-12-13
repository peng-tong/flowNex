const TOKEN_KEY = 'flownex.session.token'

export function readToken(): string {
  return window.localStorage.getItem(TOKEN_KEY) || ''
}

export function saveToken(token: string): void {
  window.localStorage.setItem(TOKEN_KEY, token)
}

export function clearToken(): void {
  window.localStorage.removeItem(TOKEN_KEY)
}
