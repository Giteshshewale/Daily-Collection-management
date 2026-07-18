const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:9090/api').replace(/\/$/, '')
const TOKEN_KEY = 'auth_token'
const USER_KEY = 'auth_user'

export const getStoredToken = () => window.localStorage.getItem(TOKEN_KEY) || window.sessionStorage.getItem(TOKEN_KEY)

export const getStoredUser = () => {
  try {
    return JSON.parse(window.localStorage.getItem(USER_KEY) || window.sessionStorage.getItem(USER_KEY) || 'null')
  } catch {
    return null
  }
}

export const storeSession = ({ accessToken, user }, remember = true) => {
  clearSession()
  const storage = remember ? window.localStorage : window.sessionStorage
  storage.setItem(TOKEN_KEY, accessToken)
  storage.setItem(USER_KEY, JSON.stringify(user))
}

export const clearSession = () => {
  window.localStorage.removeItem(TOKEN_KEY)
  window.localStorage.removeItem(USER_KEY)
  window.sessionStorage.removeItem(TOKEN_KEY)
  window.sessionStorage.removeItem(USER_KEY)
}

export const apiRequest = async (path, options = {}) => {
  const token = getStoredToken()
  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    headers: {
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...options.headers,
    },
  })
  if (response.status === 204) return null
  const body = await response.json().catch(() => null)
  if (!response.ok) {
    const error = new Error(body?.message || `Request failed (${response.status}).`)
    error.status = response.status
    error.details = body
    throw error
  }
  return body?.data ?? body
}
