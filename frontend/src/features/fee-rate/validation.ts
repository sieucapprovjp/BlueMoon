import type { FeeCode, FeeRateRequest } from './types/feeRate'

export interface FeeRateFormValues {
  feeCode: '' | FeeCode
  rate?: number
  effectiveFrom: string
  effectiveTo: string
}

export type FeeRateFormErrors = Partial<Record<keyof FeeRateFormValues, string>>

export const EMPTY_FORM_VALUES: FeeRateFormValues = {
  feeCode: '',
  rate: undefined,
  effectiveFrom: '',
  effectiveTo: '',
}

const ISO_DATE = /^\d{4}-\d{2}-\d{2}$/

function isCalendarDate(value: string): boolean {
  if (!ISO_DATE.test(value)) return false
  const date = new Date(`${value}T00:00:00Z`)
  return !Number.isNaN(date.getTime()) && date.toISOString().slice(0, 10) === value
}

export function isFirstOfMonth(value: string): boolean {
  return isCalendarDate(value) && new Date(`${value}T00:00:00Z`).getUTCDate() === 1
}

export function validateFeeRate(values: FeeRateFormValues): FeeRateFormErrors {
  const errors: FeeRateFormErrors = {}

  if (!values.feeCode) {
    errors.feeCode = 'Vui lòng chọn loại phí.'
  }

  const rate = values.rate
  if (rate === undefined || Number.isNaN(rate) || !Number.isInteger(rate)) {
    errors.rate = 'Đơn giá phải là số nguyên VND/m²/tháng.'
  } else if (values.feeCode === 'SERVICE_FEE' && (rate < 2500 || rate > 16500)) {
    errors.rate = 'Phí dịch vụ phải trong khoảng 2.500–16.500 VND/m²/tháng.'
  } else if (values.feeCode === 'MANAGEMENT_FEE' && rate < 7000) {
    errors.rate = 'Phí quản lý phải từ 7.000 VND/m²/tháng.'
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

export function toFeeRateRequest(values: FeeRateFormValues): FeeRateRequest {
  return {
    feeCode: values.feeCode as FeeCode,
    rateVndPerSquareMeter: values.rate as number,
    effectiveFrom: values.effectiveFrom,
    ...(values.effectiveTo ? { effectiveTo: values.effectiveTo } : {}),
  }
}

export function validateCloseMonth(value: string, effectiveFrom: string): string | undefined {
  if (!isFirstOfMonth(value)) return 'Chọn ngày đầu tiên của tháng kết thúc.'
  if (value <= effectiveFrom) return 'Tháng kết thúc phải sau tháng bắt đầu.'
  return undefined
}
