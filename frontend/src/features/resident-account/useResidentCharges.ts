import { useQuery } from '@tanstack/react-query'
import { getResidentCharges } from './api'

export const residentChargesKey = ['resident', 'charges'] as const

export function useResidentCharges() {
  return useQuery({ queryKey: residentChargesKey, queryFn: getResidentCharges })
}
