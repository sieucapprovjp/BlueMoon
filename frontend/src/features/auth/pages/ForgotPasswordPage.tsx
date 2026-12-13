import { Alert, Button, FieldError, Form, Input, Label, TextField } from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { requestPasswordReset } from '../api/auth'
import { validateEmail, type EmailError } from '../validation'

// Public route (FR-AUTH-015). The answer never reveals whether the email has an account.
export function ForgotPasswordPage() {
  const [email, setEmail] = useState('')
  const [errors, setErrors] = useState<EmailError>({})
  const [submitting, setSubmitting] = useState(false)
  const [done, setDone] = useState(false)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const next = validateEmail(email)
    setErrors(next)
    if (Object.keys(next).length > 0) return
    setSubmitting(true)
    try {
      await requestPasswordReset(email.trim())
    } catch {
      // Show the same confirmation on failure so the page cannot be used to probe accounts.
    } finally {
      setSubmitting(false)
      setDone(true)
    }
  }

  return (
    <main className="mx-auto flex min-h-screen max-w-sm flex-col justify-center gap-6 p-6">
      <h1 className="text-2xl font-semibold">Quên mật khẩu</h1>
      {done ? (
        <Alert status="success">
          <Alert.Content>
            <Alert.Description>
              Nếu email này thuộc một tài khoản đang hoạt động, hướng dẫn đặt lại mật khẩu đã được
              gửi. Liên kết dùng một lần và có hiệu lực 24 giờ.
            </Alert.Description>
          </Alert.Content>
        </Alert>
      ) : (
        <Form className="flex flex-col gap-5" validationBehavior="aria" onSubmit={handleSubmit}>
          <TextField
            value={email}
            onChange={setEmail}
            isInvalid={Boolean(errors.email)}
            type="email"
          >
            <Label>Email</Label>
            <Input autoComplete="username" />
            <FieldError>{errors.email}</FieldError>
          </TextField>
          <Button type="submit" variant="primary" isDisabled={submitting}>
            {submitting ? 'Đang gửi…' : 'Gửi liên kết đặt lại'}
          </Button>
        </Form>
      )}
      <Link to="/login" className="text-default-500 text-sm">
        Về trang đăng nhập
      </Link>
    </main>
  )
}
