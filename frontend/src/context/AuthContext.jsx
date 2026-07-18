import { createContext, useCallback, useEffect, useMemo, useRef, useState } from 'react'
import {
  ensureUserProfile,
  loginWithEmail,
  logoutUser,
  registerUser as createUser,
  resetPassword,
  subscribeToAuth,
} from '../services/authService'

export const AuthContext = createContext(null)

// ──── TEMPORARY DEV AUTH BYPASS ────────────────────────────────────
// Set to `false` to use the Spring Boot JWT login flow.
// This flag is automatically true when running on localhost via Vite.
const DEV_BYPASS_AUTH = false

const mockAdminUser = {
  uid: 'temp-admin-001',
  fullName: 'Pratik Admin',
  email: 'admin@dailycollection.com',
  role: 'admin',
  status: 'active',
}
// ──── END DEV BYPASS ───────────────────────────────────────────────

export function AuthProvider({ children }) {
  const [authUser, setAuthUser] = useState(null)
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const [actionLoading, setActionLoading] = useState(false)
  const userRef = useRef(null)

  useEffect(() => {
    userRef.current = user
  }, [user])

  useEffect(() => {
    // ── DEV BYPASS: skip API authentication entirely ──
    if (DEV_BYPASS_AUTH) {
      setAuthUser({ uid: mockAdminUser.uid })
      setUser(mockAdminUser)
      setLoading(false)
      return () => { } // no-op unsubscribe
    }
    // ── END DEV BYPASS ──

    const unsubscribe = subscribeToAuth(async (authUser) => {
      setLoading(!userRef.current)
      try {
        if (!authUser) {
          setAuthUser(null)
          setUser(null)
          return
        }

        const profile = await ensureUserProfile(authUser)
        setAuthUser(authUser)
        setUser(profile)
      } finally {
        setLoading(false)
      }
    })

    return unsubscribe
  }, [])

  const login = useCallback(async (credentials) => {
    setActionLoading(true)
    try {
      const profile = await loginWithEmail(credentials)
      setAuthUser(profile)
      setUser(profile)
      return profile
    } finally {
      setActionLoading(false)
    }
  }, [])

  const logout = useCallback(async () => {
    setActionLoading(true)
    try {
      await logoutUser()
    } finally {
      setAuthUser(null)
      setUser(null)
      setActionLoading(false)
    }
  }, [])

  const sendResetEmail = useCallback(async (email) => resetPassword(email), [])

  const registerUser = useCallback(async (payload) => {
    setActionLoading(true)
    try {
      return await createUser(payload)
    } finally {
      setActionLoading(false)
    }
  }, [])

  const value = useMemo(
    () => ({
      authUser,
      user,
      loading,
      actionLoading,
      isAuthenticated: Boolean(authUser && user && user.status !== 'disabled'),
      login,
      logout,
      registerUser,
      sendResetEmail,
    }),
    [actionLoading, authUser, loading, login, logout, registerUser, sendResetEmail, user],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
