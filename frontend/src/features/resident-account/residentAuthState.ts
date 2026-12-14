import { createContext } from 'react'

export interface ResidentAuthState {
  status: 'loading' | 'authenticated' | 'anonymous'
  signIn: (email: string, password: string) => Promise<void>
  signOut: () => Promise<void>
}

export const ResidentAuthStateContext = createContext<ResidentAuthState | null>(null)
