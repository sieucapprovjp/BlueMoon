import { Button, FieldError, Form, Input, Label, ListBox, Select, TextField } from '@heroui/react'
import { validateFilters, type CampaignFilters } from '../filters'
import { STATUS_FILTER_OPTIONS } from '../format'
import type { CampaignStatus } from '../types/campaign'

interface CampaignFiltersFormProps {
  value: CampaignFilters
  onChange: (filters: CampaignFilters) => void
  onApply: () => void
  onReset: () => void
}

export function CampaignFiltersForm({
  value,
  onChange,
  onApply,
  onReset,
}: CampaignFiltersFormProps) {
  const errors = validateFilters(value)

  function patch(changes: Partial<CampaignFilters>) {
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
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <TextField value={value.q} onChange={(q) => patch({ q })}>
          <Label>Tên đợt</Label>
          <Input placeholder="Tìm theo tên" autoComplete="off" />
        </TextField>

        <Select
          selectedKey={value.status || 'ALL'}
          onSelectionChange={(key) =>
            patch({
              status: key === 'ALL' ? '' : (String(key) as CampaignStatus),
            })
          }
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

        <TextField
          value={value.dateFrom}
          onChange={(dateFrom) => patch({ dateFrom })}
          type="date"
          isInvalid={Boolean(errors.dateFrom)}
        >
          <Label>Từ ngày</Label>
          <Input />
          <FieldError>{errors.dateFrom}</FieldError>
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
