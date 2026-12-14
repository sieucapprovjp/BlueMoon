import { isFirstOfMonth } from '@/features/fee-rate/validation'
import { isMetered } from './format'
import type { UtilityNoticeRequest, UtilityType } from './types/utilityCharge'

const MAX_AMOUNT = 1_000_000_000_000
const ISO_DATE = /^\d{4}-\d{2}-\d{2}$/

export interface UtilityNoticeFormValues {
  apartmentId: string
  utilityType: '' | UtilityType
  serviceMonth: string
  provider: string
  providerReference: string
  amount?: number
  dueDate: string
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
  dueDate: '',
  readingFrom: undefined,
  readingTo: undefined,
}

function isIsoDate(value: string): boolean {
  return ISO_DATE.test(value) && !Number.isNaN(Date.parse(value))
}

function decimals(value: number): number {
  const text = String(value)
  const dot = text.indexOf('.')
  return dot === -1 ? 0 : text.length - dot - 1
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
  else if (provider.length > 128) errors.provider = 'Tên nhà cung cấp tối đa 128 ký tự.'
  if (values.providerReference.trim().length > 128) {
    errors.providerReference = 'Mã tham chiếu tối đa 128 ký tự.'
  }
  const amount = values.amount
  if (amount === undefined || Number.isNaN(amount) || !Number.isInteger(amount) || amount < 1) {
    errors.amount = 'Số tiền phải là số nguyên VND lớn hơn 0.'
  } else if (amount > MAX_AMOUNT) {
    errors.amount = 'Số tiền vượt quá giới hạn cho phép.'
  }
  if (!isIsoDate(values.dueDate)) {
    errors.dueDate = 'Chọn hạn nộp.'
  } else if (!errors.serviceMonth && values.dueDate < values.serviceMonth) {
    errors.dueDate = 'Hạn nộp không được trước tháng sử dụng dịch vụ.'
  }

  const from = values.readingFrom
  const to = values.readingTo
  const hasFrom = from !== undefined && !Number.isNaN(from)
  const hasTo = to !== undefined && !Number.isNaN(to)
  if (hasFrom || hasTo) {
    if (values.utilityType && !isMetered(values.utilityType)) {
      errors.readingFrom = 'Internet không có chỉ số công tơ.'
    } else if (!hasFrom || !hasTo) {
      errors.readingTo = 'Nhập cả chỉ số đầu và chỉ số cuối, hoặc để trống cả hai.'
    } else if (from < 0 || to < 0) {
      errors.readingFrom = 'Chỉ số không được âm.'
    } else if (decimals(from) > 3 || decimals(to) > 3) {
      errors.readingFrom = 'Chỉ số tối đa 3 chữ số thập phân.'
    } else if (to < from) {
      errors.readingTo = 'Chỉ số cuối không được nhỏ hơn chỉ số đầu.'
    }
  }
  return errors
}

export function toNoticeRequest(
  values: UtilityNoticeFormValues,
  replacesNoticeId?: string,
): UtilityNoticeRequest {
  const reference = values.providerReference.trim()
  const withReadings =
    isMetered(values.utilityType) &&
    values.readingFrom !== undefined &&
    values.readingTo !== undefined
  return {
    apartmentId: values.apartmentId,
    utilityType: values.utilityType as UtilityType,
    serviceMonth: values.serviceMonth,
    provider: values.provider.trim(),
    amountVnd: values.amount as number,
    dueDate: values.dueDate,
    ...(reference ? { providerReference: reference } : {}),
    ...(withReadings ? { readingFrom: values.readingFrom, readingTo: values.readingTo } : {}),
    ...(replacesNoticeId ? { replacesNoticeId } : {}),
  }
}

export function validateVoidReason(reason: string): string | undefined {
  return reason.trim() ? undefined : 'Nhập lý do hủy.'
}
