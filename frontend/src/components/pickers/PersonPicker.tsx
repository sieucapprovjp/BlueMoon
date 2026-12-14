import { useState } from 'react'
import { usePersonList } from '@/features/person/queries/personQueries'
import type { Person } from '@/features/person/types/person'
import { RemoteSelect } from '../RemoteSelect'

interface PersonPickerProps {
  label?: string
  value: string
  onChange: (personId: string) => void
  /** Restrict to active people (registration); filters also need archived history. */
  activeOnly?: boolean
  emptyLabel?: string
  error?: string
}

function personLabel(person: Person): string {
  return person.nationalId ? `${person.fullName} · ${person.nationalId}` : person.fullName
}

/** Picks a person through the people module's list API; never duplicates its data. */
export function PersonPicker({
  label = 'Cư dân',
  value,
  onChange,
  activeOnly = false,
  emptyLabel,
  error,
}: PersonPickerProps) {
  const [term, setTerm] = useState('')
  const [selected, setSelected] = useState<Person | null>(null)
  const query = usePersonList({
    page: 0,
    size: 20,
    sort: 'fullName,asc',
    ...(term ? { q: term } : {}),
    ...(activeOnly ? { status: 'ACTIVE' as const } : {}),
  })

  return (
    <RemoteSelect<Person>
      label={label}
      searchLabel={`Tìm ${label.toLowerCase()} theo tên`}
      searchPlaceholder="Ví dụ: nguyen van a"
      items={query.data?.items ?? []}
      isLoading={query.isPending}
      selectedItem={selected}
      value={value}
      getId={(person) => person.id}
      getLabel={personLabel}
      onSearch={setTerm}
      onChange={(id, person) => {
        setSelected(person)
        onChange(id)
      }}
      emptyLabel={emptyLabel}
      error={error}
    />
  )
}
