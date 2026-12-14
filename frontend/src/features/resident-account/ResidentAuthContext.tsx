import { useCallback, useEffect, useMemo, useState, type PropsWithChildren } from 'react'
import { residentLogin, residentLogout, getResidentPortal } from './api'
import { renewResidentSession, residentSessionEvents } from './residentApiClient'
import { residentTokenStore } from './residentTokenStore'
import { ResidentAuthStateContext, type ResidentAuthState } from './residentAuthState'

export function ResidentAuthProvider({ children }: PropsWithChildren) {
  const [status, setStatus] = useState<ResidentAuthState['status']>(
    residentTokenStore.getRefreshToken() ? 'loading' : 'anonymous',
  )

  useEffect(() => {
    if (!residentTokenStore.getRefreshToken()) return
    let cancelled = false
    void (async () => {
      try {
        if (!(await renewResidentSession())) throw new Error('No resident session')
        await getResidentPortal()
        if (!cancelled) setStatus('authenticated')
      } catch {
        residentTokenStore.clear()
        if (!cancelled) setStatus('anonymous')
      }
    })()
    return () => {
      cancelled = true
    }
  }, [])

  useEffect(() => {
    const expire = () => setStatus('anonymous')
    residentSessionEvents.addEventListener('expired', expire)
    return () => residentSessionEvents.removeEventListener('expired', expire)
  }, [])

  const signIn = useCallback(async (email: string, password: string) => {
    const pair = await residentLogin(email, password)
    residentTokenStore.set(pair)
    try {
      await getResidentPortal()
      setStatus('authenticated')
    } catch (error) {
      residentTokenStore.clear()
      throw error
    }
  }, [])

  const signOut = useCallback(async () => {
    try {
      await residentLogout()
    } catch {
      // Local credentials must be removed even if the server already revoked the session.
    }
    residentTokenStore.clear()
    setStatus('anonymous')
  }, [])

  const value = useMemo(() => ({ status, signIn, signOut }), [status, signIn, signOut])
  return (
    <ResidentAuthStateContext.Provider value={value}>{children}</ResidentAuthStateContext.Provider>
  )
}
