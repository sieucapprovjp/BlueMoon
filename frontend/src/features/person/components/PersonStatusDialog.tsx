import { AlertDialog, Button, Toast, buttonVariants } from '@heroui/react'
import { toApiError } from '@/lib/api/errors'
import { useArchivePerson, useRestorePerson } from '../queries/personQueries'
import type { Person } from '../types/person'

export type PersonStatusAction = 'archive' | 'restore'

interface PersonStatusDialogProps {
  person: Person
  action: PersonStatusAction
}

interface StatusCopy {
  trigger: string
  triggerVariant: 'danger-soft' | 'secondary'
  heading: (name: string) => string
  body: string
  confirm: string
  confirmVariant: 'danger' | 'primary'
  iconStatus: 'danger' | 'success'
  success: (name: string) => string
}

const COPY: Record<PersonStatusAction, StatusCopy> = {
  archive: {
    trigger: 'Lưu trữ',
    triggerVariant: 'danger-soft',
    heading: (name) => `Lưu trữ cư dân ${name}?`,
    body: 'Cư dân sẽ được đánh dấu là đã lưu trữ. Bạn có thể khôi phục lại khi cần.',
    confirm: 'Lưu trữ',
    confirmVariant: 'danger',
    iconStatus: 'danger',
    success: (name) => `Đã lưu trữ cư dân ${name}.`,
  },
  restore: {
    trigger: 'Khôi phục',
    triggerVariant: 'secondary',
    heading: (name) => `Khôi phục cư dân ${name}?`,
    body: 'Cư dân sẽ trở lại trạng thái đang hoạt động.',
    confirm: 'Khôi phục',
    confirmVariant: 'primary',
    iconStatus: 'success',
    success: (name) => `Đã khôi phục cư dân ${name}.`,
  },
}

/**
 * Confirms a reversible status transition (`archive`/`restore`). Both directions
 * are one-step operations on `archivedAt`; the dialog only adds an explicit
 * confirmation and reports the outcome through a toast.
 */
export function PersonStatusDialog({ person, action }: PersonStatusDialogProps) {
  const archive = useArchivePerson()
  const restore = useRestorePerson()
  const copy = COPY[action]
  const mutation = action === 'archive' ? archive : restore

  function handleConfirm() {
    if (mutation.isPending) return

    mutation.mutate(person.id, {
      onSuccess: () => {
        Toast.toast.success(copy.success(person.fullName))
      },
      onError: (error) => {
        Toast.toast.danger(toApiError(error).message)
      },
    })
  }

  return (
    <AlertDialog>
      <AlertDialog.Trigger
        aria-label={`${copy.trigger} cư dân ${person.fullName}`}
        className={buttonVariants({ variant: copy.triggerVariant, size: 'sm' })}
      >
        {copy.trigger}
      </AlertDialog.Trigger>
      <AlertDialog.Backdrop>
        <AlertDialog.Container>
          <AlertDialog.Dialog>
            <AlertDialog.Header>
              <AlertDialog.Icon status={copy.iconStatus} />
              <AlertDialog.Heading>{copy.heading(person.fullName)}</AlertDialog.Heading>
            </AlertDialog.Header>
            <AlertDialog.Body>{copy.body}</AlertDialog.Body>
            <AlertDialog.Footer>
              <Button slot="close" variant="secondary" isDisabled={mutation.isPending}>
                Hủy
              </Button>
              <Button
                slot="close"
                variant={copy.confirmVariant}
                isDisabled={mutation.isPending}
                onPress={handleConfirm}
              >
                {copy.confirm}
              </Button>
            </AlertDialog.Footer>
          </AlertDialog.Dialog>
        </AlertDialog.Container>
      </AlertDialog.Backdrop>
    </AlertDialog>
  )
}
