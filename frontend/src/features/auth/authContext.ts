import { createContext } from 'react'
import type { Account } from './types/auth'

export interface AuthState {
  status: 'loading' | 'authenticated' | 'anonymous'
  account: Account | null
  signIn: (email: string, password: string) => Promise<void>
  signOut: () => Promise<void>
}

export const AuthContext = createContext<AuthState | null>(null)
