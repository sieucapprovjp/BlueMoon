import { AlertDialog, Button, Toast, buttonVariants } from '@heroui/react'
import { toApiError } from '@/lib/api/errors'
import { useRestoreApartment, useRetireApartment } from '../queries/apartmentQueries'
import type { Apartment } from '../types/apartment'

export type ApartmentStatusAction = 'retire' | 'restore'

interface ApartmentStatusDialogProps {
  apartment: Apartment
  action: ApartmentStatusAction
}

interface StatusCopy {
  trigger: string
  triggerVariant: 'danger-soft' | 'secondary'
  heading: (code: string) => string
  body: string
  confirm: string
  confirmVariant: 'danger' | 'primary'
  iconStatus: 'danger' | 'success'
  success: (code: string) => string
}

const COPY: Record<ApartmentStatusAction, StatusCopy> = {
  retire: {
    trigger: 'Ngưng',
    triggerVariant: 'danger-soft',
    heading: (code) => `Ngưng sử dụng căn hộ ${code}?`,
    body: 'Căn hộ sẽ được đánh dấu là đã ngưng sử dụng. Bạn có thể khôi phục lại khi cần.',
    confirm: 'Ngưng sử dụng',
    confirmVariant: 'danger',
    iconStatus: 'danger',
    success: (code) => `Đã ngưng sử dụng căn hộ ${code}.`,
  },
  restore: {
    trigger: 'Khôi phục',
    triggerVariant: 'secondary',
    heading: (code) => `Khôi phục căn hộ ${code}?`,
    body: 'Căn hộ sẽ trở lại trạng thái đang sử dụng.',
    confirm: 'Khôi phục',
    confirmVariant: 'primary',
    iconStatus: 'success',
    success: (code) => `Đã khôi phục căn hộ ${code}.`,
  },
}

/**
 * Confirms a reversible status transition (`retire`/`restore`). Both directions
 * are one-step operations on `retiredAt`; the dialog only adds an explicit
 * confirmation and reports the outcome through a toast.
 */
export function ApartmentStatusDialog({ apartment, action }: ApartmentStatusDialogProps) {
  const retire = useRetireApartment()
  const restore = useRestoreApartment()
  const copy = COPY[action]
  const mutation = action === 'retire' ? retire : restore

  function handleConfirm() {
    mutation.mutate(apartment.id, {
      onSuccess: () => {
        Toast.toast.success(copy.success(apartment.code))
      },
      onError: (error) => {
        Toast.toast.danger(toApiError(error).message)
      },
    })
  }

  return (
    <AlertDialog>
      <AlertDialog.Trigger
        aria-label={`${copy.trigger} căn hộ ${apartment.code}`}
        className={buttonVariants({ variant: copy.triggerVariant, size: 'sm' })}
      >
        {copy.trigger}
      </AlertDialog.Trigger>
      <AlertDialog.Backdrop>
        <AlertDialog.Container>
          <AlertDialog.Dialog>
            <AlertDialog.Header>
              <AlertDialog.Icon status={copy.iconStatus} />
              <AlertDialog.Heading>{copy.heading(apartment.code)}</AlertDialog.Heading>
            </AlertDialog.Header>
            <AlertDialog.Body>{copy.body}</AlertDialog.Body>
            <AlertDialog.Footer>
              <Button slot="close" variant="secondary">
                Hủy
              </Button>
              <Button slot="close" variant={copy.confirmVariant} onPress={handleConfirm}>
                {copy.confirm}
              </Button>
            </AlertDialog.Footer>
          </AlertDialog.Dialog>
        </AlertDialog.Container>
      </AlertDialog.Backdrop>
    </AlertDialog>
  )
}
