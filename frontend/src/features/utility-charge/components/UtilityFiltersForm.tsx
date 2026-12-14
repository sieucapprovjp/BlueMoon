import { Button, FieldError, Form, Input, Label, ListBox, Select, TextField } from '@heroui/react'
import { LIFECYCLE_LABELS, PAYMENT_STATUS_LABELS } from '@/features/billing/format'
import type { ChargeLifecycleStatus, PaymentStatus } from '@/features/billing/types/billing'
import { isFirstOfMonth } from '@/features/fee-rate/validation'
import type { UtilityFilters } from '../filters'
import { UTILITY_TYPE_OPTIONS } from '../format'
import type { UtilityType } from '../types/utilityCharge'

const ALL = 'ALL'
const PAYMENTS = Object.keys(PAYMENT_STATUS_LABELS) as PaymentStatus[]
const LIFECYCLES = Object.keys(LIFECYCLE_LABELS) as ChargeLifecycleStatus[]

interface UtilityFiltersFormProps {
  value: UtilityFilters
  onChange: (filters: UtilityFilters) => void
  onApply: () => void
  onReset: () => void
  /** Notices filter by provider; charges filter by payment status. */
  mode: 'notices' | 'charges'
}

export function UtilityFiltersForm({
  value,
  onChange,
  onApply,
  onReset,
  mode,
}: UtilityFiltersFormProps) {
  const monthError =
    value.serviceMonth && !isFirstOfMonth(value.serviceMonth)
      ? 'Chọn ngày đầu tiên của tháng.'
      : undefined

  function patch(changes: Partial<UtilityFilters>) {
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
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <TextField
          value={value.serviceMonth}
          onChange={(serviceMonth) => patch({ serviceMonth })}
          type="date"
          isInvalid={Boolean(monthError)}
        >
          <Label>Tháng dịch vụ</Label>
          <Input />
          <FieldError>{monthError}</FieldError>
        </TextField>

        <Select
          selectedKey={value.utilityType || ALL}
          onSelectionChange={(key) =>
            patch({ utilityType: key === ALL ? '' : (String(key) as UtilityType) })
          }
        >
          <Label>Loại tiện ích</Label>
          <Select.Trigger>
            <Select.Value />
            <Select.Indicator />
          </Select.Trigger>
          <Select.Popover>
            <ListBox>
              <ListBox.Item id={ALL} textValue="Tất cả loại">
                Tất cả loại
              </ListBox.Item>
              {UTILITY_TYPE_OPTIONS.map((option) => (
                <ListBox.Item key={option.id} id={option.id} textValue={option.label}>
                  {option.label}
                </ListBox.Item>
              ))}
            </ListBox>
          </Select.Popover>
        </Select>

        <Select
          selectedKey={value.status || ALL}
          onSelectionChange={(key) =>
            patch({ status: key === ALL ? '' : (String(key) as ChargeLifecycleStatus) })
          }
        >
          <Label>Hiệu lực</Label>
          <Select.Trigger>
            <Select.Value />
            <Select.Indicator />
          </Select.Trigger>
          <Select.Popover>
            <ListBox>
              <ListBox.Item id={ALL} textValue="Tất cả">
                Tất cả
              </ListBox.Item>
              {LIFECYCLES.map((status) => (
                <ListBox.Item key={status} id={status} textValue={LIFECYCLE_LABELS[status]}>
                  {LIFECYCLE_LABELS[status]}
                </ListBox.Item>
              ))}
            </ListBox>
          </Select.Popover>
        </Select>

        {mode === 'notices' ? (
          <TextField value={value.provider} onChange={(provider) => patch({ provider })}>
            <Label>Nhà cung cấp</Label>
            <Input />
          </TextField>
        ) : (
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
                {PAYMENTS.map((status) => (
                  <ListBox.Item key={status} id={status} textValue={PAYMENT_STATUS_LABELS[status]}>
                    {PAYMENT_STATUS_LABELS[status]}
                  </ListBox.Item>
                ))}
              </ListBox>
            </Select.Popover>
          </Select>
        )}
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
