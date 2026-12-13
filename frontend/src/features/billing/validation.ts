import { isFirstOfMonth } from '@/features/fee-rate/validation'

export interface BillingStepErrors {
  month?: string
  dueDate?: string
}

export function validateMonth(month: string): string | undefined {
  if (!month) return 'Chọn tháng cần chốt kỳ thu.'
  if (!isFirstOfMonth(month)) return 'Chọn ngày đầu tiên của tháng.'
  return undefined
}

/** The due date is chosen at confirmation and may not precede the billed month. */
export function validateDueDate(dueDate: string, month: string): string | undefined {
  if (!dueDate) return 'Chọn hạn nộp.'
  if (!/^\d{4}-\d{2}-\d{2}$/.test(dueDate) || Number.isNaN(Date.parse(dueDate))) {
    return 'Hạn nộp không hợp lệ.'
  }
  if (month && dueDate < month) return 'Hạn nộp không được trước ngày đầu tháng thu phí.'
  return undefined
}
