import { FieldError, Input, Label, TextField, Toast } from '@heroui/react'
import { useState } from 'react'
import { FormDialog } from '@/features/household/components/FormDialog'
import type { Account } from '@/features/auth/types/auth'
import {
  useDisableAccount,
  useIssueStaffAccount,
  useRestoreAccount,
  useSendReplacementLink,
} from '../queries/accountQueries'
import type { IssuedAccount } from '../types'
import { validateIssue, type IssueErrors } from '../validation'

function notifyOutcome(account: IssuedAccount) {
  if (account.activationEmailSent) {
    Toast.toast.success(`Đã gửi email kích hoạt tới ${account.email}.`)
  } else {
    Toast.toast.warning(
      `Chưa gửi được email tới ${account.email}. Tài khoản vẫn chờ kích hoạt; hãy gửi lại liên kết.`,
    )
  }
}

export function IssueAccountDialog() {
  const mutation = useIssueStaffAccount()
  const [email, setEmail] = useState('')
  const [fullName, setFullName] = useState('')
  const [phone, setPhone] = useState('')
  const [errors, setErrors] = useState<IssueErrors>({})

  return (
    <FormDialog
      triggerLabel="Cấp tài khoản nhân viên"
      variant="secondary"
      title="Cấp tài khoản nhân viên"
      submitLabel="Cấp tài khoản"
      onOpen={() => {
        setEmail('')
        setFullName('')
        setPhone('')
        setErrors({})
      }}
      onSubmit={async () => {
        const found = validateIssue(email, fullName, phone)
        setErrors(found)
        if (Object.keys(found).length > 0) return 'Vui lòng kiểm tra lại các trường được đánh dấu.'
        const issued = await mutation.mutateAsync({
          email: email.trim(),
          fullName: fullName.trim(),
          ...(phone.trim() ? { phone: phone.trim() } : {}),
        })
        notifyOutcome(issued)
      }}
    >
      <TextField value={email} onChange={setEmail} isInvalid={Boolean(errors.email)} type="email">
        <Label>Email</Label>
        <Input autoComplete="off" />
        <FieldError>{errors.email}</FieldError>
      </TextField>
      <TextField value={fullName} onChange={setFullName} isInvalid={Boolean(errors.fullName)}>
        <Label>Họ tên</Label>
        <Input autoComplete="off" />
        <FieldError>{errors.fullName}</FieldError>
      </TextField>
      <TextField value={phone} onChange={setPhone} isInvalid={Boolean(errors.phone)}>
        <Label>Số điện thoại (không bắt buộc)</Label>
        <Input autoComplete="off" />
        <FieldError>{errors.phone}</FieldError>
      </TextField>
    </FormDialog>
  )
}

export function ReplacementLinkDialog({ account }: { account: Account }) {
  const mutation = useSendReplacementLink()
  return (
    <FormDialog
      triggerLabel="Gửi lại liên kết"
      triggerAriaLabel={`Gửi lại liên kết kích hoạt cho ${account.email}`}
      title="Gửi liên kết kích hoạt mới"
      submitLabel="Gửi liên kết"
      onSubmit={async () => {
        notifyOutcome(await mutation.mutateAsync(account.id))
      }}
    >
      <p className="text-default-500 text-sm">
        Liên kết mới có hiệu lực 24 giờ và vô hiệu hóa mọi liên kết trước đó của {account.email}.
      </p>
    </FormDialog>
  )
}

function ReasonDialog({
  account,
  action,
  title,
  submitLabel,
  variant,
  run,
}: {
  account: Account
  action: string
  title: string
  submitLabel: string
  variant: 'secondary' | 'danger'
  run: (reason: string) => Promise<void>
}) {
  const [reason, setReason] = useState('')
  return (
    <FormDialog
      triggerLabel={action}
      triggerAriaLabel={`${action} ${account.email}`}
      variant={variant}
      title={title}
      submitLabel={submitLabel}
      onOpen={() => setReason('')}
      onSubmit={async () => {
        if (!reason.trim()) return 'Vui lòng nhập lý do.'
        await run(reason.trim())
      }}
    >
      <TextField value={reason} onChange={setReason}>
        <Label>Lý do (được lưu cùng người thực hiện và thời gian)</Label>
        <Input autoComplete="off" />
      </TextField>
    </FormDialog>
  )
}

export function DisableDialog({ account }: { account: Account }) {
  const mutation = useDisableAccount()
  return (
    <ReasonDialog
      account={account}
      action="Vô hiệu hóa"
      title={`Vô hiệu hóa ${account.email}`}
      submitLabel="Xác nhận vô hiệu hóa"
      variant="danger"
      run={async (reason) => {
        await mutation.mutateAsync({ id: account.id, reason })
        Toast.toast.success('Đã vô hiệu hóa tài khoản và thu hồi các phiên đăng nhập.')
      }}
    />
  )
}

export function RestoreDialog({ account }: { account: Account }) {
  const mutation = useRestoreAccount()
  return (
    <ReasonDialog
      account={account}
      action="Khôi phục"
      title={`Khôi phục ${account.email}`}
      submitLabel="Xác nhận khôi phục"
      variant="secondary"
      run={async (reason) => {
        await mutation.mutateAsync({ id: account.id, reason })
        Toast.toast.success('Đã khôi phục tài khoản.')
      }}
    />
  )
}
