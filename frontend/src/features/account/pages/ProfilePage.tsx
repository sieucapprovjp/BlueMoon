import {
  Alert,
  Button,
  Description,
  FieldError,
  Form,
  Input,
  Label,
  TextField,
  Toast,
} from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { changeMyPassword, updateMyProfile } from '@/features/auth/api/auth'
import { useAuth } from '@/features/auth/useAuth'
import {
  PASSWORD_HINT,
  validateChangePassword,
  type ChangePasswordErrors,
} from '@/features/auth/validation'
import { toApiError } from '@/lib/api/errors'
import { validateProfile, type ProfileErrors } from '../validation'

const ROLE_LABELS = { ACCOUNT_ADMIN: 'Quản trị viên', STAFF: 'Nhân viên' } as const

// Own account only (FR-AUTH-003, FR-AUTH-011): name and phone are editable, email/role/status are not.
export function ProfilePage() {
  const { account, updateAccount } = useAuth()
  const [fullName, setFullName] = useState(account?.fullName ?? '')
  const [phone, setPhone] = useState(account?.phone ?? '')
  const [profileErrors, setProfileErrors] = useState<ProfileErrors>({})
  const [profileFailure, setProfileFailure] = useState<string | null>(null)
  const [savingProfile, setSavingProfile] = useState(false)

  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [passwordErrors, setPasswordErrors] = useState<ChangePasswordErrors>({})
  const [passwordFailure, setPasswordFailure] = useState<string | null>(null)
  const [savingPassword, setSavingPassword] = useState(false)

  if (!account) return null

  async function saveProfile(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const found = validateProfile(fullName, phone)
    setProfileErrors(found)
    setProfileFailure(null)
    if (Object.keys(found).length > 0) return
    setSavingProfile(true)
    try {
      updateAccount(await updateMyProfile(fullName.trim(), phone.trim()))
      Toast.toast.success('Đã lưu thông tin cá nhân.')
    } catch (error) {
      setProfileFailure(toApiError(error).message)
    } finally {
      setSavingProfile(false)
    }
  }

  async function savePassword(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const found = validateChangePassword(currentPassword, newPassword, confirmPassword)
    setPasswordErrors(found)
    setPasswordFailure(null)
    if (Object.keys(found).length > 0) return
    setSavingPassword(true)
    try {
      await changeMyPassword(currentPassword, newPassword)
      setCurrentPassword('')
      setNewPassword('')
      setConfirmPassword('')
      Toast.toast.success('Đã đổi mật khẩu. Các thiết bị khác sẽ phải đăng nhập lại.')
    } catch (error) {
      const apiError = toApiError(error)
      setPasswordFailure(
        apiError.status === 422
          ? 'Mật khẩu hiện tại không đúng hoặc mật khẩu mới không đạt yêu cầu.'
          : apiError.message,
      )
    } finally {
      setSavingPassword(false)
    }
  }

  return (
    <div className="flex flex-col gap-8 p-6">
      <header>
        <h1 className="text-2xl font-semibold">Tài khoản của tôi</h1>
        <p className="text-default-500">
          {account.email} · {ROLE_LABELS[account.role]}
        </p>
      </header>

      <Form
        className="flex max-w-md flex-col gap-4"
        validationBehavior="aria"
        onSubmit={saveProfile}
      >
        <h2 className="text-lg font-medium">Thông tin cá nhân</h2>
        <TextField
          value={fullName}
          onChange={setFullName}
          isInvalid={Boolean(profileErrors.fullName)}
        >
          <Label>Họ tên</Label>
          <Input autoComplete="name" />
          <FieldError>{profileErrors.fullName}</FieldError>
        </TextField>
        <TextField value={phone} onChange={setPhone} isInvalid={Boolean(profileErrors.phone)}>
          <Label>Số điện thoại</Label>
          <Input autoComplete="tel" />
          <FieldError>{profileErrors.phone}</FieldError>
        </TextField>
        {profileFailure ? (
          <Alert status="danger">
            <Alert.Content>
              <Alert.Description>{profileFailure}</Alert.Description>
            </Alert.Content>
          </Alert>
        ) : null}
        <Button type="submit" variant="primary" isDisabled={savingProfile}>
          {savingProfile ? 'Đang lưu…' : 'Lưu thông tin'}
        </Button>
      </Form>

      <Form
        className="flex max-w-md flex-col gap-4"
        validationBehavior="aria"
        onSubmit={savePassword}
      >
        <h2 className="text-lg font-medium">Đổi mật khẩu</h2>
        <TextField
          value={currentPassword}
          onChange={setCurrentPassword}
          isInvalid={Boolean(passwordErrors.currentPassword)}
          type="password"
        >
          <Label>Mật khẩu hiện tại</Label>
          <Input autoComplete="current-password" />
          <FieldError>{passwordErrors.currentPassword}</FieldError>
        </TextField>
        <TextField
          value={newPassword}
          onChange={setNewPassword}
          isInvalid={Boolean(passwordErrors.newPassword)}
          type="password"
        >
          <Label>Mật khẩu mới</Label>
          <Input autoComplete="new-password" />
          <Description>{PASSWORD_HINT}</Description>
          <FieldError>{passwordErrors.newPassword}</FieldError>
        </TextField>
        <TextField
          value={confirmPassword}
          onChange={setConfirmPassword}
          isInvalid={Boolean(passwordErrors.confirmPassword)}
          type="password"
        >
          <Label>Nhập lại mật khẩu mới</Label>
          <Input autoComplete="new-password" />
          <FieldError>{passwordErrors.confirmPassword}</FieldError>
        </TextField>
        {passwordFailure ? (
          <Alert status="danger">
            <Alert.Content>
              <Alert.Description>{passwordFailure}</Alert.Description>
            </Alert.Content>
          </Alert>
        ) : null}
        <Button type="submit" variant="primary" isDisabled={savingPassword}>
          {savingPassword ? 'Đang lưu…' : 'Đổi mật khẩu'}
        </Button>
      </Form>
    </div>
  )
}
