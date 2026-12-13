import { Button, FieldError, Form, Input, Label, ListBox, Select, TextField } from '@heroui/react'
import { FEE_CODE_OPTIONS } from '@/features/fee-rate/format'
import type { FeeCode } from '@/features/fee-rate/types/feeRate'
import { isFirstOfMonth } from '@/features/fee-rate/validation'
import { PAYMENT_STATUS_LABELS } from '../format'
import type { ChargeFilters } from '../filters'
import type { PaymentStatus } from '../types/billing'

const ALL = 'ALL'
const STATUSES = Object.keys(PAYMENT_STATUS_LABELS) as PaymentStatus[]

interface ChargeFiltersFormProps {
  value: ChargeFilters
  onChange: (filters: ChargeFilters) => void
  onApply: () => void
  onReset: () => void
}

export function ChargeFiltersForm({ value, onChange, onApply, onReset }: ChargeFiltersFormProps) {
  const monthError =
    value.billingMonth && !isFirstOfMonth(value.billingMonth)
      ? 'Chọn ngày đầu tiên của tháng.'
      : undefined

  function patch(changes: Partial<ChargeFilters>) {
    onChange({ ...value, ...changes })
  }

  return (
    <Form
      className="flex flex-col gap-4 rounded-xl border border-default p-4"
      onSubmit={(event) => {
        event.preventDefault()
        if (!monthError) onApply()
      }}
    >
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        <TextField
          value={value.billingMonth}
          onChange={(billingMonth) => patch({ billingMonth })}
          type="date"
          isInvalid={Boolean(monthError)}
        >
          <Label>Tháng thu phí</Label>
          <Input />
          <FieldError>{monthError}</FieldError>
        </TextField>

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

        <Select
          selectedKey={value.paymentStatus || ALL}
          onSelectionChange={(key) =>
            patch({ paymentStatus: key === ALL ? '' : (String(key) as PaymentStatus) })
          }
        >
          <Label>Tình trạng thu</Label>
          <Select.Trigger>
            <Select.Value />
            <Select.Indicator />
          </Select.Trigger>
          <Select.Popover>
            <ListBox>
              <ListBox.Item id={ALL} textValue="Tất cả tình trạng">
                Tất cả tình trạng
              </ListBox.Item>
              {STATUSES.map((status) => (
                <ListBox.Item key={status} id={status} textValue={PAYMENT_STATUS_LABELS[status]}>
                  {PAYMENT_STATUS_LABELS[status]}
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
