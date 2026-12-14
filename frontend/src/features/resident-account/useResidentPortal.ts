import { useQuery } from '@tanstack/react-query'
import { getResidentPortal } from './api'

export const residentPortalKey = ['resident', 'portal'] as const

export function useResidentPortal() {
  return useQuery({ queryKey: residentPortalKey, queryFn: getResidentPortal })
}
