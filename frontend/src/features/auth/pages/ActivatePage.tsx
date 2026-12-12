import {
  Alert,
  Button,
  Description,
  FieldError,
  Form,
  Input,
  Label,
  TextField,
} from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { activateAccount } from '../api/auth'
import { PASSWORD_HINT, validateActivation, type ActivationErrors } from '../validation'

// Public route outside the shell. The emailed link carries `accountId` and
// `token` as query parameters (FR-AUTH-005); the token is single-use and valid for 24 hours.
export function ActivatePage() {
  const [params] = useSearchParams()
  const accountId = params.get('accountId')
  const token = params.get('token')
  const navigate = useNavigate()

  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [errors, setErrors] = useState<ActivationErrors>({})
  const [failure, setFailure] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  if (!accountId || !token) {
    return (
      <main className="mx-auto flex min-h-screen max-w-sm flex-col justify-center gap-4 p-6">
        <Alert status="danger">
          <Alert.Content>
            <Alert.Title>Liên kết kích hoạt không hợp lệ</Alert.Title>
            <Alert.Description>
              Hãy mở lại liên kết trong email hoặc nhờ quản trị viên gửi liên kết mới.
            </Alert.Description>
          </Alert.Content>
        </Alert>
      </main>
    )
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const next = validateActivation(newPassword, confirmPassword)
    setErrors(next)
    setFailure(null)
    if (Object.keys(next).length > 0) return
    setSubmitting(true)
    try {
      await activateAccount(accountId!, token!, newPassword)
      void navigate('/login', { replace: true })
    } catch (error) {
      const apiError = toApiError(error)
      if (apiError.status === 401) {
        setFailure('Liên kết kích hoạt không hợp lệ, đã hết hạn hoặc đã được sử dụng.')
      } else if (apiError.status === 409) {
        setFailure('Tài khoản đã được kích hoạt hoặc đã bị vô hiệu hóa.')
      } else {
        setFailure(apiError.message)
      }
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <main className="mx-auto flex min-h-screen max-w-sm flex-col justify-center gap-6 p-6">
      <h1 className="text-2xl font-semibold">Kích hoạt tài khoản</h1>
      <Form className="flex flex-col gap-5" validationBehavior="aria" onSubmit={handleSubmit}>
        <TextField
          value={newPassword}
          onChange={setNewPassword}
          isInvalid={Boolean(errors.newPassword)}
          type="password"
        >
          <Label>Mật khẩu mới</Label>
          <Input autoComplete="new-password" />
          <Description>{PASSWORD_HINT}</Description>
          <FieldError>{errors.newPassword}</FieldError>
        </TextField>
        <TextField
          value={confirmPassword}
          onChange={setConfirmPassword}
          isInvalid={Boolean(errors.confirmPassword)}
          type="password"
        >
          <Label>Nhập lại mật khẩu</Label>
          <Input autoComplete="new-password" />
          <FieldError>{errors.confirmPassword}</FieldError>
        </TextField>
        {failure ? (
          <Alert status="danger">
            <Alert.Content>
              <Alert.Description>{failure}</Alert.Description>
            </Alert.Content>
          </Alert>
        ) : null}
        <div className="flex gap-2">
          <Button type="submit" variant="primary" isDisabled={submitting}>
            {submitting ? 'Đang kích hoạt…' : 'Kích hoạt'}
          </Button>
          <Link to="/login" className="text-default-500 self-center text-sm">
            Về trang đăng nhập
          </Link>
        </div>
      </Form>
    </main>
  )
}
