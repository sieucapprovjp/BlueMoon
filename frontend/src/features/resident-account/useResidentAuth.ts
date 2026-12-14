import { useContext } from 'react'
import { ResidentAuthStateContext, type ResidentAuthState } from './residentAuthState'

export function useResidentAuth(): ResidentAuthState {
  const context = useContext(ResidentAuthStateContext)
  if (!context) throw new Error('useResidentAuth must be used within ResidentAuthProvider')
  return context
}
