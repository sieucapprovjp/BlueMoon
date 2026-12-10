import { Button, FieldError, Form, Input, Label, ListBox, Select, TextField } from '@heroui/react'
import { STATUS_FILTER_OPTIONS } from '../format'
import { validateFilters, type TemporaryRecordFilters } from '../filters'
import type { TemporaryRecordStatusFilter } from '../types/temporaryRecord'
import { PersonPicker } from './PersonPicker'

interface TemporaryRecordFiltersFormProps {
  value: TemporaryRecordFilters
  onChange: (filters: TemporaryRecordFilters) => void
  onApply: () => void
  onReset: () => void
}

export function TemporaryRecordFiltersForm({
  value,
  onChange,
  onApply,
  onReset,
}: TemporaryRecordFiltersFormProps) {
  const errors = validateFilters(value)

  function patch(changes: Partial<TemporaryRecordFilters>) {
    onChange({ ...value, ...changes })
  }

  return (
    <Form
      className="flex flex-col gap-4 rounded-xl border border-default p-4"
      onSubmit={(event) => {
        event.preventDefault()
        if (Object.keys(errors).length === 0) onApply()
      }}
    >
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        <PersonPicker
          label="Cư dân"
          value={value.personId}
          onChange={(personId) => patch({ personId })}
          emptyLabel="Tất cả cư dân"
        />

        <TextField
          value={value.householdId}
          onChange={(householdId) => patch({ householdId })}
          isInvalid={Boolean(errors.householdId)}
        >
          <Label>Mã hộ</Label>
          <Input placeholder="UUID của hộ" autoComplete="off" />
          <FieldError>{errors.householdId}</FieldError>
        </TextField>

        <Select
          selectedKey={value.status}
          onSelectionChange={(key) => patch({ status: String(key) as TemporaryRecordStatusFilter })}
        >
          <Label>Trạng thái</Label>
          <Select.Trigger>
            <Select.Value />
            <Select.Indicator />
          </Select.Trigger>
          <Select.Popover>
            <ListBox>
              {STATUS_FILTER_OPTIONS.map((option) => (
                <ListBox.Item key={option.id} id={option.id} textValue={option.label}>
                  {option.label}
                </ListBox.Item>
              ))}
            </ListBox>
          </Select.Popover>
        </Select>

        <TextField value={value.dateFrom} onChange={(dateFrom) => patch({ dateFrom })} type="date">
          <Label>Từ ngày</Label>
          <Input />
        </TextField>

        <TextField
          value={value.dateTo}
          onChange={(dateTo) => patch({ dateTo })}
          type="date"
          isInvalid={Boolean(errors.dateTo)}
        >
          <Label>Đến ngày (không gồm)</Label>
          <Input />
          <FieldError>{errors.dateTo}</FieldError>
        </TextField>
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
