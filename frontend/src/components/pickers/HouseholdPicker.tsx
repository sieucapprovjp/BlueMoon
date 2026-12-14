import { useState } from 'react'
import { householdLabel } from '@/features/household/format'
import { useHousehold, useHouseholdList } from '@/features/household/queries/householdQueries'
import type { Household } from '@/features/household/types/household'
import { RemoteSelect } from '../RemoteSelect'

interface HouseholdPickerProps {
  label?: string
  value: string
  onChange: (householdId: string) => void
  /** Restrict to active households (registration); filters also need closed history. */
  activeOnly?: boolean
  emptyLabel?: string
  error?: string
}

/** Picks a household through the household module's list API (C3); never duplicates its data. */
export function HouseholdPicker({
  label = 'Hộ gia đình',
  value,
  onChange,
  activeOnly = false,
  emptyLabel,
  error,
}: HouseholdPickerProps) {
  const [term, setTerm] = useState('')
  const [selected, setSelected] = useState<Household | null>(null)
  const query = useHouseholdList({
    page: 0,
    size: 20,
    ...(term ? { q: term } : {}),
    ...(activeOnly ? { status: 'ACTIVE' as const } : {}),
  })
  // A preselected id (for example from a saved filter) is resolved through getHousehold.
  const resolved = useHousehold(selected || !value ? undefined : value)

  return (
    <RemoteSelect<Household>
      label={label}
      searchLabel="Tìm hộ theo chủ hộ hoặc căn hộ"
      searchPlaceholder="Tên chủ hộ hoặc mã căn hộ"
      items={query.data?.items ?? []}
      isLoading={query.isPending}
      selectedItem={selected ?? resolved.data ?? null}
      value={value}
      getId={(household) => household.id}
      getLabel={householdLabel}
      onSearch={setTerm}
      onChange={(id, household) => {
        setSelected(household)
        onChange(id)
      }}
      emptyLabel={emptyLabel}
      error={error}
    />
  )
}
