import { Button, Form, Input, Label, ListBox, Select, TextField } from '@heroui/react'
import { VEHICLE_STATUS_LABELS, VEHICLE_TYPE_OPTIONS } from '../format'
import type { VehicleFilters } from '../filters'
import type { VehicleStatus, VehicleType } from '../types/vehicle'

const ALL = 'ALL'
const STATUSES = Object.keys(VEHICLE_STATUS_LABELS) as VehicleStatus[]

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
        <TextField value={value.plate} onChange={(plate) => patch({ plate })}>
          <Label>Biển số</Label>
          <Input placeholder="Ví dụ: 59A1-123.45" />
        </TextField>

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

        <Select
          selectedKey={value.status || ALL}
          onSelectionChange={(key) =>
            patch({ status: key === ALL ? '' : (String(key) as VehicleStatus) })
          }
        >
          <Label>Trạng thái đăng ký</Label>
          <Select.Trigger>
            <Select.Value />
            <Select.Indicator />
          </Select.Trigger>
          <Select.Popover>
            <ListBox>
              <ListBox.Item id={ALL} textValue="Tất cả trạng thái">
                Tất cả trạng thái
              </ListBox.Item>
              {STATUSES.map((status) => (
                <ListBox.Item key={status} id={status} textValue={VEHICLE_STATUS_LABELS[status]}>
                  {VEHICLE_STATUS_LABELS[status]}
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
