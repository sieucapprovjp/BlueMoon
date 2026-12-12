// Usability checks only; the backend stays authoritative.
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

export interface IssueErrors {
  email?: string
  fullName?: string
  phone?: string
}

export function validateIssue(email: string, fullName: string, phone: string): IssueErrors {
  const errors: IssueErrors = {}
  const trimmed = email.trim()
  if (!trimmed) errors.email = 'Vui lòng nhập email.'
  else if (!EMAIL_PATTERN.test(trimmed)) errors.email = 'Email không hợp lệ.'
  if (!fullName.trim()) errors.fullName = 'Vui lòng nhập họ tên.'
  else if (fullName.trim().length > 255) errors.fullName = 'Họ tên tối đa 255 ký tự.'
  if (phone.trim().length > 32) errors.phone = 'Số điện thoại tối đa 32 ký tự.'
  return errors
}

export interface ProfileErrors {
  fullName?: string
  phone?: string
}

export function validateProfile(fullName: string, phone: string): ProfileErrors {
  const { fullName: nameError, phone: phoneError } = validateIssue('a@b.co', fullName, phone)
  return {
    ...(nameError ? { fullName: nameError } : {}),
    ...(phoneError ? { phone: phoneError } : {}),
  }
}
