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
import { resetPassword } from '../api/auth'
import { PASSWORD_HINT, validateActivation, type ActivationErrors } from '../validation'

// Public route. The emailed link carries only `token` (FR-AUTH-015): single-use, valid 24 hours.
export function ResetPasswordPage() {
  const [params] = useSearchParams()
  const token = params.get('token')
  const navigate = useNavigate()

  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [errors, setErrors] = useState<ActivationErrors>({})
  const [failure, setFailure] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  if (!token) {
    return (
      <main className="mx-auto flex min-h-screen max-w-sm flex-col justify-center gap-4 p-6">
        <Alert status="danger">
          <Alert.Content>
            <Alert.Title>Liên kết đặt lại không hợp lệ</Alert.Title>
            <Alert.Description>
              Hãy mở lại liên kết trong email hoặc yêu cầu một liên kết mới.
            </Alert.Description>
          </Alert.Content>
        </Alert>
        <Link to="/forgot-password" className="text-default-500 text-sm">
          Yêu cầu liên kết mới
        </Link>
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
      await resetPassword(token!, newPassword)
      void navigate('/login', { replace: true })
    } catch (error) {
      const apiError = toApiError(error)
      setFailure(
        apiError.status === 401
          ? 'Liên kết không hợp lệ, đã hết hạn hoặc đã được sử dụng.'
          : apiError.message,
      )
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <main className="mx-auto flex min-h-screen max-w-sm flex-col justify-center gap-6 p-6">
      <h1 className="text-2xl font-semibold">Đặt lại mật khẩu</h1>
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
        <Button type="submit" variant="primary" isDisabled={submitting}>
          {submitting ? 'Đang lưu…' : 'Đặt lại mật khẩu'}
        </Button>
      </Form>
    </main>
  )
}
