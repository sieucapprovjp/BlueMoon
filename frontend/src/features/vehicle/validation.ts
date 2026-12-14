import { isFirstOfMonth } from '@/features/fee-rate/validation'
import type { VehicleRegisterRequest, VehicleType, VehicleUpdateRequest } from './types/vehicle'

const ISO_DATE = /^\d{4}-\d{2}-\d{2}$/
export const MAX_PLATE_LENGTH = 32

/** Mirrors the server: uppercase and remove whitespace; other characters are kept as typed. */
export function normalizePlate(raw: string): string {
  return raw.toUpperCase().replace(/[\p{Z}\s]/gu, '')
}

export function validatePlate(raw: string): string | undefined {
  const plate = normalizePlate(raw)
  if (!plate) return 'Nhập biển số xe.'
  if (plate.length > MAX_PLATE_LENGTH) return `Biển số tối đa ${MAX_PLATE_LENGTH} ký tự.`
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
}

export const EMPTY_VEHICLE_FORM: VehicleFormValues = {
  plateNumber: '',
  vehicleType: '',
  householdId: '',
  startDate: '',
}

export type VehicleFormErrors = Partial<Record<keyof VehicleFormValues, string>>

export function validateVehicleForm(values: VehicleFormValues): VehicleFormErrors {
  const errors: VehicleFormErrors = {}
  const plateError = validatePlate(values.plateNumber)
  if (plateError) errors.plateNumber = plateError
  if (!values.vehicleType) errors.vehicleType = 'Chọn loại xe.'
  if (!values.householdId) errors.householdId = 'Chọn hộ gia đình đăng ký xe.'
  if (!isIsoDate(values.startDate)) errors.startDate = 'Chọn ngày bắt đầu đăng ký.'
  return errors
}

export function toRegisterRequest(values: VehicleFormValues): VehicleRegisterRequest {
  return {
    householdId: values.householdId,
    plateNumber: normalizePlate(values.plateNumber),
    vehicleType: values.vehicleType as VehicleType,
    startDate: values.startDate,
  }
}

export interface VehicleEditValues {
  plateNumber: string
  vehicleType: VehicleType
}

export type VehicleEditErrors = Partial<Record<keyof VehicleEditValues, string>>

export function validateVehicleEdit(values: VehicleEditValues): VehicleEditErrors {
  const errors: VehicleEditErrors = {}
  const plateError = validatePlate(values.plateNumber)
  if (plateError) errors.plateNumber = plateError
  return errors
}

/** Sends only what changed. */
export function toUpdateRequest(
  original: VehicleEditValues,
  values: VehicleEditValues,
): VehicleUpdateRequest {
  const plate = normalizePlate(values.plateNumber)
  return {
    ...(plate !== original.plateNumber ? { plateNumber: plate } : {}),
    ...(values.vehicleType !== original.vehicleType ? { vehicleType: values.vehicleType } : {}),
  }
}

/** The end date is the first day outside the registration, so it must follow the start date. */
export function validateEffectiveTo(effectiveTo: string, startDate: string): string | undefined {
  if (!isIsoDate(effectiveTo)) return 'Chọn ngày kết thúc đăng ký.'
  if (effectiveTo <= startDate) return 'Ngày kết thúc phải sau ngày bắt đầu đăng ký.'
  return undefined
}

export { isFirstOfMonth }
