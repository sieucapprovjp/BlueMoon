import { Button, Form, Input, Label, ListBox, Select, TextField } from '@heroui/react'
import { VEHICLE_TYPE_OPTIONS } from '../format'
import type { VehicleFilters } from '../filters'
import type { VehicleType } from '../types/vehicle'

const ALL = 'ALL'

interface VehicleFiltersFormProps {
  value: VehicleFilters
  onChange: (filters: VehicleFilters) => void
  onApply: () => void
  onReset: () => void
}

export function VehicleFiltersForm({ value, onChange, onApply, onReset }: VehicleFiltersFormProps) {
  function patch(changes: Partial<VehicleFilters>) {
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
        <Select
          selectedKey={value.vehicleType || ALL}
          onSelectionChange={(key) =>
            patch({ vehicleType: key === ALL ? '' : (String(key) as VehicleType) })
          }
        >
          <Label>Loại xe</Label>
          <Select.Trigger>
            <Select.Value />
            <Select.Indicator />
          </Select.Trigger>
          <Select.Popover>
            <ListBox>
              <ListBox.Item id={ALL} textValue="Tất cả loại xe">
                Tất cả loại xe
              </ListBox.Item>
              {VEHICLE_TYPE_OPTIONS.map((option) => (
                <ListBox.Item key={option.id} id={option.id} textValue={option.label}>
                  {option.label}
                </ListBox.Item>
              ))}
            </ListBox>
          </Select.Popover>
        </Select>

        <TextField value={value.activeOn} onChange={(activeOn) => patch({ activeOn })} type="date">
          <Label>Đang đăng ký vào ngày</Label>
          <Input />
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
