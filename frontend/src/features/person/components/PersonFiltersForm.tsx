import { Button, Form, Input, Label, ListBox, SearchField, Select, TextField } from '@heroui/react'
import type { PersonStatusFilter } from '../types/person'
import type { PersonFilters } from '../filters'

interface PersonFiltersFormProps {
  value: PersonFilters
  onChange: (filters: PersonFilters) => void
  onApply: () => void
  onReset: () => void
}

const STATUS_OPTIONS: { id: PersonStatusFilter; label: string }[] = [
  { id: 'ALL', label: 'Tất cả trạng thái' },
  { id: 'ACTIVE', label: 'Đang hoạt động' },
  { id: 'ARCHIVED', label: 'Đã lưu trữ' },
]

export function PersonFiltersForm({ value, onChange, onApply, onReset }: PersonFiltersFormProps) {
  function patch(changes: Partial<PersonFilters>) {
    onChange({ ...value, ...changes })
  }

  return (
    <Form
      className="flex flex-col gap-4 rounded-xl border border-default p-4"
      onSubmit={(event) => {
        event.preventDefault()
        onApply()
      }}
    >
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        <SearchField value={value.q} onChange={(q) => patch({ q })}>
          <Label>Tìm theo tên</Label>
          <SearchField.Group>
            <SearchField.SearchIcon />
            <SearchField.Input placeholder="Ví dụ: nguyen van a" />
            <SearchField.ClearButton aria-label="Xóa tìm kiếm tên" />
          </SearchField.Group>
        </SearchField>

        <TextField value={value.nationalId} onChange={(nationalId) => patch({ nationalId })}>
          <Label>Số CCCD</Label>
          <Input placeholder="12 chữ số" />
        </TextField>

        <TextField value={value.email} onChange={(email) => patch({ email })} type="email">
          <Label>Email</Label>
          <Input placeholder="Ví dụ: nguyen@example.com" />
        </TextField>

        <TextField value={value.phone} onChange={(phone) => patch({ phone })}>
          <Label>Số điện thoại</Label>
          <Input placeholder="Ví dụ: 0912 345 678" />
        </TextField>

        <Select
          selectedKey={value.status}
          onSelectionChange={(key) => patch({ status: String(key) as PersonStatusFilter })}
        >
          <Label>Trạng thái</Label>
          <Select.Trigger>
            <Select.Value />
            <Select.Indicator />
          </Select.Trigger>
          <Select.Popover>
            <ListBox>
              {STATUS_OPTIONS.map((option) => (
                <ListBox.Item key={option.id} id={option.id}>
                  {option.label}
                </ListBox.Item>
              ))}
            </ListBox>
          </Select.Popover>
        </Select>
      </div>

      <div className="flex flex-wrap gap-2">
        <Button type="submit" variant="primary" size="sm">
          Tìm kiếm
        </Button>
        <Button variant="ghost" size="sm" onPress={onReset}>
          Xóa bộ lọc
        </Button>
      </div>
    </Form>
  )
}
