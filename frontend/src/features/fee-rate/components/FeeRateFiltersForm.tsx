import { Button, FieldError, Form, Input, Label, ListBox, Select, TextField } from '@heroui/react'
import { FEE_CODE_OPTIONS } from '../format'
import { validateFilters, type FeeRateFilters } from '../filters'
import type { FeeCode } from '../types/feeRate'

interface FeeRateFiltersFormProps {
  value: FeeRateFilters
  onChange: (filters: FeeRateFilters) => void
  onApply: () => void
  onReset: () => void
}

const ALL = 'ALL'

export function FeeRateFiltersForm({ value, onChange, onApply, onReset }: FeeRateFiltersFormProps) {
  const errors = validateFilters(value)

  function patch(changes: Partial<FeeRateFilters>) {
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
        <Select
          selectedKey={value.feeCode || ALL}
          onSelectionChange={(key) =>
            patch({ feeCode: key === ALL ? '' : (String(key) as FeeCode) })
          }
        >
          <Label>Loại phí</Label>
          <Select.Trigger>
            <Select.Value />
            <Select.Indicator />
          </Select.Trigger>
          <Select.Popover>
            <ListBox>
              <ListBox.Item id={ALL} textValue="Tất cả loại phí">
                Tất cả loại phí
              </ListBox.Item>
              {FEE_CODE_OPTIONS.map((option) => (
                <ListBox.Item key={option.id} id={option.id} textValue={option.label}>
                  {option.label}
                </ListBox.Item>
              ))}
            </ListBox>
          </Select.Popover>
        </Select>

        <TextField
          value={value.effectiveMonth}
          onChange={(effectiveMonth) => patch({ effectiveMonth })}
          type="date"
          isInvalid={Boolean(errors.effectiveMonth)}
        >
          <Label>Áp dụng trong tháng</Label>
          <Input />
          <FieldError>{errors.effectiveMonth}</FieldError>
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
