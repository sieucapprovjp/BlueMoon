import {
  AlertDialog,
  Button,
  FieldError,
  Input,
  Label,
  ListBox,
  Select,
  TextField,
  Toast,
  buttonVariants,
} from '@heroui/react'
import { useState } from 'react'
import { toApiError } from '@/lib/api/errors'
import { VEHICLE_TYPE_OPTIONS } from '../format'
import { useUpdateVehicle } from '../queries/vehicleQueries'
import type { Vehicle, VehicleType } from '../types/vehicle'
import { toUpdateRequest, validateVehicleEdit, type VehicleEditValues } from '../validation'

/** Corrects a mistyped plate, type, or description; the server locks the type once billed. */
export function EditVehicleDialog({ vehicle }: { vehicle: Vehicle }) {
  const original: VehicleEditValues = {
    plateNumber: vehicle.plateNumber,
    vehicleType: vehicle.vehicleType,
    description: vehicle.description ?? '',
  }
  const [values, setValues] = useState<VehicleEditValues>(original)
  const update = useUpdateVehicle(vehicle.id)
  const errors = validateVehicleEdit(values)
  const request = toUpdateRequest(original, values)
  const unchanged = Object.keys(request).length === 0
  const invalid = Object.keys(errors).length > 0

  function handleConfirm() {
    update.mutate(request, {
      onSuccess: () => Toast.toast.success('Đã cập nhật phương tiện.'),
      onError: (failure) => Toast.toast.danger(toApiError(failure).message),
    })
  }

  return (
    <AlertDialog>
      <AlertDialog.Trigger
        aria-label={`Sửa xe ${vehicle.plateNumber}`}
        className={buttonVariants({ variant: 'secondary', size: 'sm' })}
      >
        Sửa
      </AlertDialog.Trigger>
      <AlertDialog.Backdrop>
        <AlertDialog.Container>
          <AlertDialog.Dialog>
            <AlertDialog.Header>
              <AlertDialog.Icon status="accent" />
              <AlertDialog.Heading>Sửa xe {vehicle.plateNumber}</AlertDialog.Heading>
            </AlertDialog.Header>
            <AlertDialog.Body>
              <div className="flex flex-col gap-4">
                <TextField
                  value={values.plateNumber}
                  onChange={(plateNumber) => setValues({ ...values, plateNumber })}
                  isInvalid={Boolean(errors.plateNumber)}
                >
                  <Label>Biển số</Label>
                  <Input />
                  <FieldError>{errors.plateNumber}</FieldError>
                </TextField>
                <Select
                  selectedKey={values.vehicleType}
                  onSelectionChange={(key) =>
                    setValues({ ...values, vehicleType: String(key) as VehicleType })
                  }
                >
                  <Label>Loại xe</Label>
                  <Select.Trigger>
                    <Select.Value />
                    <Select.Indicator />
                  </Select.Trigger>
                  <Select.Popover>
                    <ListBox>
                      {VEHICLE_TYPE_OPTIONS.map((option) => (
                        <ListBox.Item key={option.id} id={option.id} textValue={option.label}>
                          {option.label}
                        </ListBox.Item>
                      ))}
                    </ListBox>
                  </Select.Popover>
                </Select>
                <TextField
                  value={values.description}
                  onChange={(description) => setValues({ ...values, description })}
                  isInvalid={Boolean(errors.description)}
                >
                  <Label>Mô tả (không bắt buộc)</Label>
                  <Input />
                  <FieldError>{errors.description}</FieldError>
                </TextField>
              </div>
            </AlertDialog.Body>
            <AlertDialog.Footer>
              <Button slot="close" variant="secondary">
                Hủy
              </Button>
              <Button
                slot="close"
                variant="primary"
                isDisabled={invalid || unchanged || update.isPending}
                onPress={handleConfirm}
              >
                Lưu thay đổi
              </Button>
            </AlertDialog.Footer>
          </AlertDialog.Dialog>
        </AlertDialog.Container>
      </AlertDialog.Backdrop>
    </AlertDialog>
  )
}
