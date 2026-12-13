// Mirrors the ADR-012 password policy for usability; the backend stays authoritative.
export const PASSWORD_HINT = 'Tối thiểu 8 ký tự, gồm chữ hoa, chữ thường và chữ số.'

export function isPasswordValid(password: string): boolean {
  return (
    password.length >= 8 && /[A-Z]/.test(password) && /[a-z]/.test(password) && /\d/.test(password)
  )
}

export interface LoginErrors {
  email?: string
  password?: string
}

export function validateLogin(email: string, password: string): LoginErrors {
  const errors: LoginErrors = {}
  if (!email.trim()) errors.email = 'Vui lòng nhập email.'
  if (!password) errors.password = 'Vui lòng nhập mật khẩu.'
  return errors
}

export interface ActivationErrors {
  newPassword?: string
  confirmPassword?: string
}

export function validateActivation(newPassword: string, confirmPassword: string): ActivationErrors {
  const errors: ActivationErrors = {}
  if (!isPasswordValid(newPassword)) errors.newPassword = PASSWORD_HINT
  if (newPassword !== confirmPassword) errors.confirmPassword = 'Mật khẩu nhập lại không khớp.'
  return errors
}

export interface EmailError {
  email?: string
}

export function validateEmail(email: string): EmailError {
  return email.trim() ? {} : { email: 'Vui lòng nhập email.' }
}

export interface ChangePasswordErrors extends ActivationErrors {
  currentPassword?: string
}

export function validateChangePassword(
  currentPassword: string,
  newPassword: string,
  confirmPassword: string,
): ChangePasswordErrors {
  const errors: ChangePasswordErrors = validateActivation(newPassword, confirmPassword)
  if (!currentPassword) errors.currentPassword = 'Vui lòng nhập mật khẩu hiện tại.'
  return errors
}
