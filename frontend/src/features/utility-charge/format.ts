import type { UtilityType } from './types/utilityCharge'

export const UTILITY_TYPE_LABELS: Record<UtilityType, string> = {
  ELECTRICITY: 'Điện',
  WATER: 'Nước',
  INTERNET: 'Internet',
}

export const UTILITY_TYPE_OPTIONS: { id: UtilityType; label: string }[] = [
  { id: 'ELECTRICITY', label: UTILITY_TYPE_LABELS.ELECTRICITY },
  { id: 'WATER', label: UTILITY_TYPE_LABELS.WATER },
  { id: 'INTERNET', label: UTILITY_TYPE_LABELS.INTERNET },
]

/** Meter readings apply to electricity and water only (ADR-020). */
export function isMetered(type: UtilityType | ''): boolean {
  return type === 'ELECTRICITY' || type === 'WATER'
}
