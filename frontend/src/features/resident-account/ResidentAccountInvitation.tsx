import { Alert, Button, Chip, Skeleton, Toast } from '@heroui/react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { toApiError } from '@/lib/api/errors'
import { getHouseholdResidentAccount, inviteHouseholdRepresentative } from './api'

export function ResidentAccountInvitation({ householdId }: { householdId: string }) {
  const client = useQueryClient()
  const query = useQuery({
    queryKey: ['resident-account', householdId],
    queryFn: () => getHouseholdResidentAccount(householdId),
  })
  const invite = useMutation({
    mutationFn: () => inviteHouseholdRepresentative(householdId),
    onSuccess: async (result) => {
      await client.invalidateQueries({ queryKey: ['resident-account', householdId] })
      if (result.activationEmailSent) {
        Toast.toast.success(`Đã gửi lời mời kích hoạt tới ${result.email}.`)
      } else {
        Toast.toast.warning(
          'Chưa gửi được email; tài khoản vẫn chờ kích hoạt. Hãy thử gửi lại liên kết.',
        )
      }
    },
  })

  if (query.isPending) return <Skeleton className="h-20 w-full rounded-md" />
  if (query.error || !query.data) {
    return (
      <Alert status="danger">
        <Alert.Content>
          <Alert.Title>Không tải được trạng thái tài khoản cư dân</Alert.Title>
          <Alert.Description>{toApiError(query.error).message}</Alert.Description>
        </Alert.Content>
      </Alert>
    )
  }

  const account = query.data
  const active = account.status === 'ACTIVE'
  const buttonLabel =
    account.status === 'PENDING_ACTIVATION'
      ? 'Gửi lại liên kết kích hoạt'
      : active
        ? 'Tài khoản đã kích hoạt'
        : 'Gửi lời mời tài khoản cư dân'

  return (
    <section className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-default p-4">
      <div className="flex flex-col gap-1">
        <h2 className="font-medium">Tài khoản đại diện hộ</h2>
        <p className="text-default-500 text-sm">
          {account.representativeName} · {account.email}
        </p>
      </div>
      {active ? (
        <Chip color="success" variant="soft">
          <Chip.Label>Đang hoạt động</Chip.Label>
        </Chip>
      ) : (
        <Button variant="secondary" isDisabled={invite.isPending} onPress={() => invite.mutate()}>
          {invite.isPending ? 'Đang gửi…' : buttonLabel}
        </Button>
      )}
      {invite.error ? (
        <p className="w-full text-sm text-danger">{toApiError(invite.error).message}</p>
      ) : null}
    </section>
  )
}
