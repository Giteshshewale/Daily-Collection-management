import { apiRequest, clearSession, getStoredUser, storeSession } from './apiClient'

const normalizeUser = (user = {}) => {
  const userId = String(user.id || user.userId || user.uid || '')
  return {
  userId,
  id: userId,
  uid: userId,
  username: user.username || '',
  fullName: user.fullName || user.email || '',
  email: user.email || '',
  mobile: user.mobile || '',
  role: String(user.role || 'COLLECTOR').toLowerCase(),
  status: String(user.status || 'ACTIVE').toLowerCase(),
  permissions: user.permissions || {},
  profileImage: user.profileImage || '',
  }
}

export const subscribeToAuth = (callback) => {
  queueMicrotask(() => {
    const storedUser = getStoredUser()
    callback(storedUser ? normalizeUser(storedUser) : null)
  })
  return () => {}
}

export const getUserProfile = async (userId) => {
  const user = getStoredUser()
  return user && (String(user.id) === String(userId) || String(user.userId) === String(userId))
    ? normalizeUser(user)
    : null
}

export const ensureUserProfile = async (user) => normalizeUser(user)

export const loginWithEmail = async ({ email, password, rememberMe = true }) => {
  const response = await apiRequest('/auth/login', {
    method: 'POST',
    body: JSON.stringify({ usernameOrEmail: email.trim().toLowerCase(), password }),
  })
  const user = normalizeUser(response.user)
  storeSession({ accessToken: response.accessToken, user }, rememberMe)
  return user
}

export const logoutUser = async () => {
  try {
    await apiRequest('/auth/logout', { method: 'POST' })
  } finally {
    clearSession()
  }
}

export const resetPassword = async () => {
  throw new Error('Password reset is not available yet. Please contact an administrator.')
}

export const forgotPassword = resetPassword

export const registerUser = async ({ fullName, email, password, role = 'collector' }) => {
  const normalizedEmail = email.trim().toLowerCase()
  const response = await apiRequest('/auth/register', {
    method: 'POST',
    body: JSON.stringify({
      username: normalizedEmail.split('@')[0],
      email: normalizedEmail,
      password,
      fullName: fullName.trim(),
      role: role.toUpperCase(),
    }),
  })
  return normalizeUser(response.user)
}

export default {
  subscribeToAuth, getUserProfile, ensureUserProfile, loginWithEmail,
  logoutUser, resetPassword, forgotPassword, registerUser,
}
