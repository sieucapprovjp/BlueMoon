import { isFirstOfMonth } from '@/features/fee-rate/validation'
import { isMetered } from './format'
import type { UtilityNoticeRequest, UtilityType } from './types/utilityCharge'

const MAX_AMOUNT = 1_000_000_000_000

export interface UtilityNoticeFormValues {
  apartmentId: string
  utilityType: '' | UtilityType
  serviceMonth: string
  provider: string
  providerReference: string
  amount?: number
  readingFrom?: number
  readingTo?: number
}

export type UtilityNoticeFormErrors = Partial<Record<keyof UtilityNoticeFormValues, string>>

export const EMPTY_NOTICE_FORM: UtilityNoticeFormValues = {
  apartmentId: '',
  utilityType: '',
  serviceMonth: '',
  provider: '',
  providerReference: '',
  amount: undefined,
  readingFrom: undefined,
  readingTo: undefined,
}

function present(value: number | undefined): value is number {
  return value !== undefined && !Number.isNaN(value)
}

/** Readings are whole numbers: required for electricity and water, forbidden for internet. */
function validateReadings(values: UtilityNoticeFormValues, errors: UtilityNoticeFormErrors) {
  if (!values.utilityType) return
  const from = values.readingFrom
  const to = values.readingTo
  if (!isMetered(values.utilityType)) {
    if (present(from) || present(to)) errors.readingFrom = 'Internet không có chỉ số công tơ.'
    return
  }
  if (!present(from)) errors.readingFrom = 'Nhập chỉ số đầu.'
  else if (!Number.isInteger(from) || from < 0) {
    errors.readingFrom = 'Chỉ số đầu phải là số nguyên không âm.'
  }
  if (!present(to)) errors.readingTo = 'Nhập chỉ số cuối.'
  else if (!Number.isInteger(to) || to < 0) {
    errors.readingTo = 'Chỉ số cuối phải là số nguyên không âm.'
  } else if (present(from) && !errors.readingFrom && to < from) {
    errors.readingTo = 'Chỉ số cuối không được nhỏ hơn chỉ số đầu.'
  }
}

export function validateNotice(values: UtilityNoticeFormValues): UtilityNoticeFormErrors {
  const errors: UtilityNoticeFormErrors = {}
  if (!values.apartmentId) errors.apartmentId = 'Chọn căn hộ.'
  if (!values.utilityType) errors.utilityType = 'Chọn loại tiện ích.'
  if (!isFirstOfMonth(values.serviceMonth)) {
    errors.serviceMonth = 'Chọn ngày đầu tiên của tháng sử dụng dịch vụ.'
  }
  const provider = values.provider.trim()
  if (!provider) errors.provider = 'Nhập tên nhà cung cấp.'
  else if (provider.length > 120) errors.provider = 'Tên nhà cung cấp tối đa 120 ký tự.'
  if (values.providerReference.trim().length > 128) {
    errors.providerReference = 'Mã tham chiếu tối đa 128 ký tự.'
  }
  const amount = values.amount
  if (amount === undefined || Number.isNaN(amount) || !Number.isInteger(amount) || amount < 1) {
    errors.amount = 'Số tiền phải là số nguyên VND lớn hơn 0.'
  } else if (amount > MAX_AMOUNT) {
    errors.amount = 'Số tiền vượt quá giới hạn cho phép.'
  }
  validateReadings(values, errors)
  return errors
}

export function toNoticeRequest(values: UtilityNoticeFormValues): UtilityNoticeRequest {
  const reference = values.providerReference.trim()
  const metered = isMetered(values.utilityType)
  return {
    apartmentId: values.apartmentId,
    utilityType: values.utilityType as UtilityType,
    serviceMonth: values.serviceMonth,
    provider: values.provider.trim(),
    amount: values.amount as number,
    ...(reference ? { providerReference: reference } : {}),
    ...(metered ? { readingFrom: values.readingFrom, readingTo: values.readingTo } : {}),
  }
}

export function validateReason(reason: string): string | undefined {
  return reason.trim() ? undefined : 'Nhập lý do.'
}
