import type { PersonGender, PersonRequest } from './types/person'

export interface PersonFormValues {
  fullName: string
  gender?: PersonGender | null
  phone?: string | null
  email?: string | null
  nationalId?: string | null
}

export interface PersonFormErrors {
  fullName?: string
  gender?: string
  phone?: string
  email?: string
  nationalId?: string
}

export const EMPTY_FORM_VALUES: PersonFormValues = {
  fullName: '',
  gender: null,
  phone: null,
  email: null,
  nationalId: null,
}

// Client-side usability validation. The backend remains authoritative; these
// rules mirror the `PersonRequest` constraints in the OpenAPI contract.
export function validatePerson(values: PersonFormValues): PersonFormErrors {
  const errors: PersonFormErrors = {}

  const fullName = values.fullName.trim()
  if (!fullName) {
    errors.fullName = 'Vui lòng nhập họ tên.'
  } else if (fullName.length > 255) {
    errors.fullName = 'Họ tên tối đa 255 ký tự.'
  }

  if (
    values.nationalId !== undefined &&
    values.nationalId !== null &&
    values.nationalId.trim() !== ''
  ) {
    if (!/^\d{12}$/.test(values.nationalId.trim())) {
      errors.nationalId = 'Số CCCD phải gồm đúng 12 chữ số.'
    }
  }

  if (values.email !== undefined && values.email !== null && values.email.trim() !== '') {
    // Mirrors the backend `@Email` constraint, which does not require a dot in the domain.
    if (!/^[^\s@]+@[^\s@]+$/.test(values.email.trim())) {
      errors.email = 'Email không hợp lệ.'
    }
  }

  if (values.phone !== undefined && values.phone !== null && values.phone.trim() !== '') {
    if (values.phone.trim().length > 32) {
      errors.phone = 'Số điện thoại tối đa 32 ký tự.'
    }
  }

  return errors
}

/** Call only after `validatePerson` reported no errors. */
export function toPersonRequest(values: PersonFormValues): PersonRequest {
  return {
    fullName: values.fullName.trim(),
    gender: values.gender ?? null,
    phone: values.phone?.trim() || null,
    email: values.email?.trim() || null,
    nationalId: values.nationalId?.trim() || null,
  }
}
