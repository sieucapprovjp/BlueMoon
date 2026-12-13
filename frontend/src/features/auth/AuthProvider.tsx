import { useCallback, useEffect, useMemo, useState, type PropsWithChildren } from 'react'
import { getCurrentAccount, login, logout } from './api/auth'
import { AuthContext, type AuthState } from './authContext'
import { renewSession, sessionEvents } from './session'
import { tokenStore } from './tokenStore'
import type { Account } from './types/auth'

export function AuthProvider({ children }: PropsWithChildren) {
  const [account, setAccount] = useState<Account | null>(null)
  const [status, setStatus] = useState<AuthState['status']>(
    tokenStore.getRefreshToken() ? 'loading' : 'anonymous',
  )

  // Restore a persisted session once: rotate the refresh token, then load the profile.
  useEffect(() => {
    if (!tokenStore.getRefreshToken()) return
    let cancelled = false
    void (async () => {
      try {
        if (!(await renewSession())) throw new Error('no session')
        const current = await getCurrentAccount()
        if (!cancelled) {
          setAccount(current)
          setStatus('authenticated')
        }
      } catch {
        tokenStore.clear()
        if (!cancelled) setStatus('anonymous')
      }
    })()
    return () => {
      cancelled = true
    }
  }, [])

  useEffect(() => {
    const expire = () => {
      setAccount(null)
      setStatus('anonymous')
    }
    sessionEvents.addEventListener('expired', expire)
    return () => sessionEvents.removeEventListener('expired', expire)
  }, [])

  const signIn = useCallback(async (email: string, password: string) => {
    const pair = await login(email, password)
    tokenStore.set(pair)
    setAccount(await getCurrentAccount())
    setStatus('authenticated')
  }, [])

  const signOut = useCallback(async () => {
    try {
      await logout()
    } catch {
      // The local session is dropped even when the server already revoked it.
    }
    tokenStore.clear()
    setAccount(null)
    setStatus('anonymous')
  }, [])

  const value = useMemo(
    () => ({ status, account, signIn, signOut, updateAccount: setAccount }),
    [status, account, signIn, signOut],
  )
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
