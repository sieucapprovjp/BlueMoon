import type { ApartmentRequest } from './types/apartment'

export interface ApartmentFormValues {
  code: string
  floor?: number
  areaSquareMeters?: number
}

export interface ApartmentFormErrors {
  code?: string
  floor?: string
  areaSquareMeters?: string
}

export const EMPTY_FORM_VALUES: ApartmentFormValues = {
  code: '',
}

// Client-side usability validation. The backend remains authoritative; these
// rules mirror the `ApartmentRequest` constraints in the OpenAPI contract.
export function validateApartment(values: ApartmentFormValues): ApartmentFormErrors {
  const errors: ApartmentFormErrors = {}

  const code = values.code.trim()
  if (!code) {
    errors.code = 'Vui lòng nhập mã căn hộ.'
  } else if (code.length > 32) {
    errors.code = 'Mã căn hộ tối đa 32 ký tự.'
  }

  if (values.floor === undefined) {
    errors.floor = 'Vui lòng nhập tầng.'
  } else if (!Number.isInteger(values.floor) || values.floor < 1 || values.floor > 30) {
    errors.floor = 'Tầng phải là số nguyên từ 1 đến 30.'
  }

  if (values.areaSquareMeters === undefined) {
    errors.areaSquareMeters = 'Vui lòng nhập diện tích.'
  } else if (values.areaSquareMeters <= 0) {
    errors.areaSquareMeters = 'Diện tích phải lớn hơn 0.'
  }

  return errors
}

/** Call only after `validateApartment` reported no errors. */
export function toApartmentRequest(values: ApartmentFormValues): ApartmentRequest {
  return {
    code: values.code.trim(),
    floor: values.floor ?? 0,
    areaSquareMeters: values.areaSquareMeters ?? 0,
  }
}
