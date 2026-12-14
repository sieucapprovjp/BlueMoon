import { Alert, Button, FieldError, Form, Input, Label, TextField } from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { useResidentAuth } from './useResidentAuth'
import { validateLogin, type LoginErrors } from '@/features/auth/validation'

export function ResidentLoginPage() {
  const { status, signIn } = useResidentAuth()
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [errors, setErrors] = useState<LoginErrors>({})
  const [failure, setFailure] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  if (status === 'authenticated') return <Navigate to="/resident" replace />

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const next = validateLogin(email, password)
    setErrors(next)
    setFailure(null)
    if (Object.keys(next).length > 0) return
    setSubmitting(true)
    try {
      await signIn(email.trim(), password)
      void navigate('/resident', { replace: true })
    } catch (error) {
      const apiError = toApiError(error)
      setFailure(apiError.status === 401 ? 'Email hoặc mật khẩu không đúng.' : apiError.message)
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <main className="mx-auto flex min-h-screen max-w-sm flex-col justify-center gap-6 p-6">
      <div>
        <h1 className="text-2xl font-semibold">Cổng cư dân BlueMoon</h1>
        <p className="text-default-500 mt-1 text-sm">
          Đăng nhập bằng email được mời làm đại diện hộ.
        </p>
      </div>
      <Form className="flex flex-col gap-5" validationBehavior="aria" onSubmit={handleSubmit}>
        <TextField value={email} onChange={setEmail} isInvalid={Boolean(errors.email)} type="email">
          <Label>Email</Label>
          <Input autoComplete="username" />
          <FieldError>{errors.email}</FieldError>
        </TextField>
        <TextField
          value={password}
          onChange={setPassword}
          isInvalid={Boolean(errors.password)}
          type="password"
        >
          <Label>Mật khẩu</Label>
          <Input autoComplete="current-password" />
          <FieldError>{errors.password}</FieldError>
        </TextField>
        {failure ? (
          <Alert status="danger">
            <Alert.Content>
              <Alert.Description>{failure}</Alert.Description>
            </Alert.Content>
          </Alert>
        ) : null}
        <Button type="submit" variant="primary" isDisabled={submitting}>
          {submitting ? 'Đang đăng nhập…' : 'Đăng nhập'}
        </Button>
        <Link to="/login" className="text-default-500 text-sm">
          Đăng nhập dành cho nhân viên
        </Link>
      </Form>
    </main>
  )
}
