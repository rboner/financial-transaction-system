import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { api } from '../api/endpoints'
import { ApiError, setUnauthorizedHandler, tokenStore } from '../api/client'
import type { Me } from '../api/types'

interface AuthState {
  user: Me | null
  loading: boolean
  restoreError: unknown
  retryRestore: () => void
  login: (username: string, password: string) => Promise<Me>
  logout: () => void
}

const AuthContext = createContext<AuthState | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const [user, setUser] = useState<Me | null>(null)
  const [loading, setLoading] = useState(() => tokenStore.get() !== null)
  const [restoreError, setRestoreError] = useState<unknown>(null)

  const logout = useCallback(() => {
    tokenStore.clear()
    setUser(null)
    queryClient.clear()
  }, [queryClient])

  const restoreSession = useCallback(() => {
    api.me()
      .then(setUser)
      .catch((error) => {
        // On a 401 the client has already cleared the token and signed out; anything else keeps the token.
        if (!(error instanceof ApiError && error.status === 401)) setRestoreError(error)
      })
      .finally(() => setLoading(false))
  }, [])

  useEffect(() => {
    setUnauthorizedHandler(logout)
    if (tokenStore.get()) restoreSession()
  }, [logout, restoreSession])

  const retryRestore = useCallback(() => {
    setRestoreError(null)
    setLoading(true)
    restoreSession()
  }, [restoreSession])

  const login = useCallback(async (username: string, password: string) => {
    const response = await api.login(username, password)
    tokenStore.set(response.accessToken)
    setUser(response.user)
    return response.user
  }, [])

  const value = useMemo(
    () => ({ user, loading, restoreError, retryRestore, login, logout }),
    [user, loading, restoreError, retryRestore, login, logout],
  )
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthState {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth must be used inside AuthProvider')
  return context
}

export function useCurrentUser(): Me {
  const { user } = useAuth()
  if (!user) throw new Error('No authenticated user')
  return user
}
