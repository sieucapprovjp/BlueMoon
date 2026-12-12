import {
  Alert,
  Button,
  Form,
  Label,
  ListBox,
  NumberField,
  SearchField,
  Select,
  TextField,
  Input,
} from '@heroui/react'
import type { ApartmentFilters, ApartmentStatusFilter } from '../filters'

interface ApartmentFiltersFormProps {
  value: ApartmentFilters
  /** Inline message for a client-side filter combination problem. */
  errorMessage: string | null
  onChange: (filters: ApartmentFilters) => void
  onApply: () => void
  onReset: () => void
}

const STATUS_OPTIONS: { id: ApartmentStatusFilter; label: string }[] = [
  { id: 'ALL', label: 'Tất cả trạng thái' },
  { id: 'ACTIVE', label: 'Đang sử dụng' },
  { id: 'RETIRED', label: 'Đã ngưng' },
]

function toOptionalNumber(value: number): number | undefined {
  return Number.isNaN(value) ? undefined : value
}

export function ApartmentFiltersForm({
  value,
  errorMessage,
  onChange,
  onApply,
  onReset,
}: ApartmentFiltersFormProps) {
  function patch(changes: Partial<ApartmentFilters>) {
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
        <SearchField value={value.code} onChange={(code) => patch({ code })}>
          <Label>Mã căn hộ</Label>
          <SearchField.Group>
            <SearchField.SearchIcon />
            <SearchField.Input placeholder="Ví dụ: A101" />
            <SearchField.ClearButton aria-label="Xóa mã căn hộ" />
          </SearchField.Group>
        </SearchField>

        <NumberField
          value={value.floor}
          onChange={(floor) => patch({ floor: toOptionalNumber(floor) })}
          minValue={1}
          maxValue={30}
        >
          <Label>Tầng</Label>
          <NumberField.Group>
            <NumberField.Input />
          </NumberField.Group>
        </NumberField>

        <Select
          selectedKey={value.status}
          onSelectionChange={(key) => patch({ status: String(key) as ApartmentStatusFilter })}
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

        <NumberField
          value={value.minArea}
          onChange={(minArea) => patch({ minArea: toOptionalNumber(minArea) })}
          minValue={0}
        >
          <Label>Diện tích từ (m²)</Label>
          <NumberField.Group>
            <NumberField.Input />
          </NumberField.Group>
        </NumberField>

        <NumberField
          value={value.maxArea}
          onChange={(maxArea) => patch({ maxArea: toOptionalNumber(maxArea) })}
        >
          <Label>Diện tích đến (m²)</Label>
          <NumberField.Group>
            <NumberField.Input />
          </NumberField.Group>
        </NumberField>
        <TextField value={value.ownerId ?? ''} onChange={(ownerId) => patch({ ownerId })}>
          <Label>Mã chủ sở hữu (UUID)</Label>
          <Input />
        </TextField>
        <TextField
          value={value.householdId ?? ''}
          onChange={(householdId) => patch({ householdId })}
        >
          <Label>Mã hộ gia đình (UUID)</Label>
          <Input />
        </TextField>
      </div>

      {errorMessage ? (
        <Alert status="warning">
          <Alert.Content>
            <Alert.Description>{errorMessage}</Alert.Description>
          </Alert.Content>
        </Alert>
      ) : null}

      <div className="flex flex-wrap gap-2">
        <Button type="submit" variant="primary" size="sm">
          Tìm kiếm
        </Button>
        <Button variant="ghost" size="sm" onPress={onReset}>
          Xóa lọc
        </Button>
      </div>
    </Form>
  )
}
