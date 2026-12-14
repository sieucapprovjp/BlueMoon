import { useState } from 'react'
import { useApartmentList } from '@/features/apartment/queries/apartmentQueries'
import type { Apartment } from '@/features/apartment/types/apartment'
import { RemoteSelect } from '../RemoteSelect'

interface ApartmentPickerProps {
  value: string
  onChange: (apartmentId: string) => void
  error?: string
}

/** Picks an active apartment through the apartment module's list API. */
export function ApartmentPicker({ value, onChange, error }: ApartmentPickerProps) {
  const [term, setTerm] = useState('')
  const [selected, setSelected] = useState<Apartment | null>(null)
  const query = useApartmentList({
    page: 0,
    size: 20,
    sort: 'code,asc',
    status: 'ACTIVE',
    ...(term ? { code: term } : {}),
  })

  return (
    <RemoteSelect<Apartment>
      label="Căn hộ"
      searchLabel="Tìm căn hộ theo mã"
      searchPlaceholder="Ví dụ: A-0101"
      items={query.data?.items ?? []}
      isLoading={query.isPending}
      selectedItem={selected}
      value={value}
      getId={(apartment) => apartment.id}
      getLabel={(apartment) => `${apartment.code} · tầng ${apartment.floor}`}
      onSearch={setTerm}
      onChange={(id, apartment) => {
        setSelected(apartment)
        onChange(id)
      }}
      error={error}
    />
  )
}
