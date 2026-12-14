import { isFirstOfMonth } from '@/features/fee-rate/validation'
import type { ParkingFeeCode, ParkingRateRequest } from './types/parkingFee'

const MAX_RATE = 1_000_000_000_000

export interface ParkingRateFormValues {
  feeCode: '' | ParkingFeeCode
  rate?: number
  effectiveFrom: string
  effectiveTo: string
}

export type ParkingRateFormErrors = Partial<Record<keyof ParkingRateFormValues, string>>

export const EMPTY_PARKING_RATE_FORM: ParkingRateFormValues = {
  feeCode: '',
  rate: undefined,
  effectiveFrom: '',
  effectiveTo: '',
}

/** The amount is configured by the owner of the building; the client imposes only sanity limits. */
export function validateParkingRate(values: ParkingRateFormValues): ParkingRateFormErrors {
  const errors: ParkingRateFormErrors = {}
  if (!values.feeCode) errors.feeCode = 'Chọn loại xe.'
  const rate = values.rate
  if (rate === undefined || Number.isNaN(rate) || !Number.isInteger(rate) || rate < 1) {
    errors.rate = 'Đơn giá phải là số nguyên VND/xe/tháng lớn hơn 0.'
  } else if (rate > MAX_RATE) {
    errors.rate = 'Đơn giá vượt quá giới hạn cho phép.'
  }
  if (!isFirstOfMonth(values.effectiveFrom)) {
    errors.effectiveFrom = 'Chọn ngày đầu tiên của tháng bắt đầu.'
  }
  if (values.effectiveTo) {
    if (!isFirstOfMonth(values.effectiveTo)) {
      errors.effectiveTo = 'Chọn ngày đầu tiên của tháng kết thúc.'
    } else if (!errors.effectiveFrom && values.effectiveTo <= values.effectiveFrom) {
      errors.effectiveTo = 'Tháng kết thúc phải sau tháng bắt đầu.'
    }
  }
  return errors
}

export function toParkingRateRequest(values: ParkingRateFormValues): ParkingRateRequest {
  return {
    feeCode: values.feeCode as ParkingFeeCode,
    rateVndPerVehicle: values.rate as number,
    effectiveFrom: values.effectiveFrom,
    ...(values.effectiveTo ? { effectiveTo: values.effectiveTo } : {}),
  }
}

export function validateConfirmMonth(month: string): string | undefined {
  if (!month) return 'Chọn tháng cần chốt phí gửi xe.'
  if (!isFirstOfMonth(month)) return 'Chọn ngày đầu tiên của tháng.'
  return undefined
}
