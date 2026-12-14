import {
  AlertDialog,
  Button,
  FieldError,
  Input,
  Label,
  TextField,
  Toast,
  buttonVariants,
} from '@heroui/react'
import { useState } from 'react'
import { toApiError } from '@/lib/api/errors'
import { formatDate } from '@/lib/format/date'
import { useDeregisterVehicle } from '../queries/vehicleQueries'
import type { Vehicle } from '../types/vehicle'
import { validateEffectiveTo } from '../validation'

/** Ends the open registration; the end date is the first day the vehicle is no longer billed. */
export function DeregisterVehicleDialog({ vehicle }: { vehicle: Vehicle }) {
  const [endDate, setEndDate] = useState('')
  const deregister = useDeregisterVehicle(vehicle.id)
  const startDate = vehicle.registrations[0]?.startDate ?? ''
  const error = endDate ? validateEffectiveTo(endDate, startDate) : undefined

  function handleConfirm() {
    deregister.mutate(
      { effectiveTo: endDate },
      {
        onSuccess: () => Toast.toast.success(`Đã ngừng đăng ký xe ${vehicle.plateNumber}.`),
        onError: (failure) => Toast.toast.danger(toApiError(failure).message),
      },
    )
  }

  return (
    <AlertDialog>
      <AlertDialog.Trigger
        aria-label={`Ngừng đăng ký xe ${vehicle.plateNumber}`}
        className={buttonVariants({ variant: 'danger-soft', size: 'sm' })}
      >
        Ngừng đăng ký
      </AlertDialog.Trigger>
      <AlertDialog.Backdrop>
        <AlertDialog.Container>
          <AlertDialog.Dialog>
            <AlertDialog.Header>
              <AlertDialog.Icon status="warning" />
              <AlertDialog.Heading>Ngừng đăng ký xe {vehicle.plateNumber}?</AlertDialog.Heading>
            </AlertDialog.Header>
            <AlertDialog.Body>
              <div className="flex flex-col gap-3">
                <p>
                  Xe không bị tính phí gửi xe cho các tháng mà ngày đầu tháng nằm từ ngày kết thúc
                  trở đi. Đăng ký bắt đầu từ {formatDate(startDate)}. Các khoản phí đã chốt giữ
                  nguyên.
                </p>
                <TextField
                  value={endDate}
                  onChange={setEndDate}
                  type="date"
                  isInvalid={Boolean(error)}
                >
                  <Label>Ngày kết thúc (ngày đầu tiên không còn đăng ký)</Label>
                  <Input />
                  <FieldError>{error}</FieldError>
                </TextField>
              </div>
            </AlertDialog.Body>
            <AlertDialog.Footer>
              <Button slot="close" variant="secondary">
                Hủy
              </Button>
              <Button
                slot="close"
                variant="danger"
                isDisabled={!endDate || Boolean(error) || deregister.isPending}
                onPress={handleConfirm}
              >
                Ngừng đăng ký
              </Button>
            </AlertDialog.Footer>
          </AlertDialog.Dialog>
        </AlertDialog.Container>
      </AlertDialog.Backdrop>
    </AlertDialog>
  )
}
