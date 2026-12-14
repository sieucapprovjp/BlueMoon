import { FieldError, Label, ListBox, SearchField, Select } from '@heroui/react'
import { useEffect, useState } from 'react'

interface RemoteSelectProps<T> {
  label: string
  searchLabel: string
  searchPlaceholder: string
  /** Current search results from the owning module's list API. */
  items: T[]
  isLoading: boolean
  /** Option shown even when it is outside the current search results. */
  selectedItem: T | null
  value: string
  getId: (item: T) => string
  getLabel: (item: T) => string
  onSearch: (term: string) => void
  onChange: (id: string, item: T | null) => void
  /** Adds an "unselected" option that clears the value (used by filters). */
  emptyLabel?: string
  error?: string
}

const SEARCH_DEBOUNCE_MS = 300

/**
 * Searchable single select backed by a remote list. Search text is debounced into
 * `onSearch`; the chosen item is kept in the option list so a later search never
 * drops the current selection.
 */
export function RemoteSelect<T>({
  label,
  searchLabel,
  searchPlaceholder,
  items,
  isLoading,
  selectedItem,
  value,
  getId,
  getLabel,
  onSearch,
  onChange,
  emptyLabel,
  error,
}: RemoteSelectProps<T>) {
  const [term, setTerm] = useState('')

  useEffect(() => {
    const handle = setTimeout(() => onSearch(term.trim()), SEARCH_DEBOUNCE_MS)
    return () => clearTimeout(handle)
  }, [term, onSearch])

  const options =
    selectedItem && !items.some((item) => getId(item) === getId(selectedItem))
      ? [selectedItem, ...items]
      : items

  return (
    <div className="flex flex-col gap-2">
      <SearchField value={term} onChange={setTerm}>
        <Label>{searchLabel}</Label>
        <SearchField.Group>
          <SearchField.SearchIcon />
          <SearchField.Input placeholder={searchPlaceholder} />
          <SearchField.ClearButton aria-label={`Xóa ${searchLabel.toLowerCase()}`} />
        </SearchField.Group>
      </SearchField>

      <Select
        selectedKey={value}
        onSelectionChange={(key) => {
          const id = key === null ? '' : String(key)
          onChange(id, options.find((item) => getId(item) === id) ?? null)
        }}
        isInvalid={Boolean(error)}
        placeholder={isLoading ? 'Đang tải…' : 'Chọn…'}
      >
        <Label>{label}</Label>
        <Select.Trigger>
          <Select.Value />
          <Select.Indicator />
        </Select.Trigger>
        <Select.Popover>
          <ListBox>
            {emptyLabel ? (
              <ListBox.Item id="" textValue={emptyLabel}>
                {emptyLabel}
              </ListBox.Item>
            ) : null}
            {options.map((item) => (
              <ListBox.Item key={getId(item)} id={getId(item)} textValue={getLabel(item)}>
                {getLabel(item)}
              </ListBox.Item>
            ))}
          </ListBox>
        </Select.Popover>
        <FieldError>{error}</FieldError>
      </Select>
    </div>
  )
}
