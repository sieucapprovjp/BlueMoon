import { Button, FieldError, Form, Input, Label, ListBox, Select, TextField } from '@heroui/react'
import { validateReceiptFilters, type ReceiptFilters } from '../filters'
import { METHOD_OPTIONS, RECEIPT_STATUS_LABELS } from '../format'
import type { PaymentMethod, ReceiptStatus } from '../types/paymentReceipt'

const ALL = 'ALL'

interface ReceiptFiltersFormProps {
  value: ReceiptFilters
  onChange: (filters: ReceiptFilters) => void
  onApply: () => void
  onReset: () => void
  /** Prefix used to name the number field, so one page may host several filter forms. */
  numberPlaceholder?: string
}

export function ReceiptFiltersForm({
  value,
  onChange,
  onApply,
  onReset,
  numberPlaceholder = 'PAY-0000',
}: ReceiptFiltersFormProps) {
  const errors = validateReceiptFilters(value)

  function patch(changes: Partial<ReceiptFilters>) {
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
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
        <TextField
          value={value.receiptNumber}
          onChange={(receiptNumber) => patch({ receiptNumber })}
        >
          <Label>Số phiếu</Label>
          <Input placeholder={numberPlaceholder} />
        </TextField>

        <Select
          selectedKey={value.paymentMethod || ALL}
          onSelectionChange={(key) =>
            patch({ paymentMethod: key === ALL ? '' : (String(key) as PaymentMethod) })
          }
        >
          <Label>Hình thức</Label>
          <Select.Trigger>
            <Select.Value />
            <Select.Indicator />
          </Select.Trigger>
          <Select.Popover>
            <ListBox>
              <ListBox.Item id={ALL} textValue="Tất cả hình thức">
                Tất cả hình thức
              </ListBox.Item>
              {METHOD_OPTIONS.map((option) => (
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
            patch({ status: key === ALL ? '' : (String(key) as ReceiptStatus) })
          }
        >
          <Label>Trạng thái</Label>
          <Select.Trigger>
            <Select.Value />
            <Select.Indicator />
          </Select.Trigger>
          <Select.Popover>
            <ListBox>
              <ListBox.Item id={ALL} textValue="Tất cả trạng thái">
                Tất cả trạng thái
              </ListBox.Item>
              {(Object.keys(RECEIPT_STATUS_LABELS) as ReceiptStatus[]).map((status) => (
                <ListBox.Item key={status} id={status} textValue={RECEIPT_STATUS_LABELS[status]}>
                  {RECEIPT_STATUS_LABELS[status]}
                </ListBox.Item>
              ))}
            </ListBox>
          </Select.Popover>
        </Select>

        <TextField value={value.paidFrom} onChange={(paidFrom) => patch({ paidFrom })} type="date">
          <Label>Thu từ ngày</Label>
          <Input />
        </TextField>

        <TextField
          value={value.paidTo}
          onChange={(paidTo) => patch({ paidTo })}
          type="date"
          isInvalid={Boolean(errors.paidTo)}
        >
          <Label>Thu đến ngày</Label>
          <Input />
          <FieldError>{errors.paidTo}</FieldError>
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
