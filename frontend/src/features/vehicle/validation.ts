import { isFirstOfMonth } from '@/features/fee-rate/validation'
import type { VehicleRegisterRequest, VehicleType, VehicleUpdateRequest } from './types/vehicle'

const PLATE_PATTERN = /^[0-9A-Z]{4,12}$/
const ISO_DATE = /^\d{4}-\d{2}-\d{2}$/

/** Mirrors the server (ADR-020): trim, uppercase, drop whitespace, hyphens, and dots. */
export function normalizePlate(raw: string): string {
  return raw
    .trim()
    .toUpperCase()
    .replace(/[\p{Z}\s.-]/gu, '')
}

export function isValidPlate(normalized: string): boolean {
  return PLATE_PATTERN.test(normalized)
}

export function validatePlate(raw: string): string | undefined {
  if (!raw.trim()) return 'Nhập biển số xe.'
  if (!isValidPlate(normalizePlate(raw))) {
    return 'Biển số gồm 4–12 chữ cái hoặc chữ số sau khi bỏ khoảng trắng, dấu gạch ngang và dấu chấm.'
  }
  return undefined
}

function isIsoDate(value: string): boolean {
  return ISO_DATE.test(value) && !Number.isNaN(Date.parse(value))
}

export interface VehicleFormValues {
  plateNumber: string
  vehicleType: '' | VehicleType
  householdId: string
  startDate: string
  description: string
}

export const EMPTY_VEHICLE_FORM: VehicleFormValues = {
  plateNumber: '',
  vehicleType: '',
  householdId: '',
  startDate: '',
  description: '',
}

export type VehicleFormErrors = Partial<Record<keyof VehicleFormValues, string>>

/** `today` is the business date (YYYY-MM-DD); a registration cannot start after it. */
export function validateVehicleForm(values: VehicleFormValues, today: string): VehicleFormErrors {
  const errors: VehicleFormErrors = {}
  const plateError = validatePlate(values.plateNumber)
  if (plateError) errors.plateNumber = plateError
  if (!values.vehicleType) errors.vehicleType = 'Chọn loại xe.'
  if (!values.householdId) errors.householdId = 'Chọn hộ gia đình đăng ký xe.'
  if (!isIsoDate(values.startDate)) {
    errors.startDate = 'Chọn ngày bắt đầu đăng ký.'
  } else if (values.startDate > today) {
    errors.startDate = 'Ngày bắt đầu không được ở tương lai.'
  }
  if (values.description.trim().length > 255) errors.description = 'Mô tả tối đa 255 ký tự.'
  return errors
}

export function toRegisterRequest(values: VehicleFormValues): VehicleRegisterRequest {
  const description = values.description.trim()
  return {
    plateNumber: normalizePlate(values.plateNumber),
    vehicleType: values.vehicleType as VehicleType,
    householdId: values.householdId,
    startDate: values.startDate,
    ...(description ? { description } : {}),
  }
}

export interface VehicleEditValues {
  plateNumber: string
  vehicleType: VehicleType
  description: string
}

export type VehicleEditErrors = Partial<Record<keyof VehicleEditValues, string>>

export function validateVehicleEdit(values: VehicleEditValues): VehicleEditErrors {
  const errors: VehicleEditErrors = {}
  const plateError = validatePlate(values.plateNumber)
  if (plateError) errors.plateNumber = plateError
  if (values.description.trim().length > 255) errors.description = 'Mô tả tối đa 255 ký tự.'
  return errors
}

/** Sends only what changed, so the server's type lock never triggers for an untouched type. */
export function toUpdateRequest(
  original: VehicleEditValues,
  values: VehicleEditValues,
): VehicleUpdateRequest {
  const plate = normalizePlate(values.plateNumber)
  const description = values.description.trim()
  return {
    ...(plate !== original.plateNumber ? { plateNumber: plate } : {}),
    ...(values.vehicleType !== original.vehicleType ? { vehicleType: values.vehicleType } : {}),
    ...(description !== original.description.trim() && description ? { description } : {}),
  }
}

/** The end date is the first day outside the registration, so it must follow the start date. */
export function validateEndDate(endDate: string, startDate: string): string | undefined {
  if (!isIsoDate(endDate)) return 'Chọn ngày kết thúc đăng ký.'
  if (endDate <= startDate) return 'Ngày kết thúc phải sau ngày bắt đầu đăng ký.'
  return undefined
}

export { isFirstOfMonth }
