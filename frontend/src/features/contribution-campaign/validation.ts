import type { CampaignRequest } from './types/campaign'

export interface CampaignFormValues {
  name: string
  description: string
  startDate: string
  endDate: string
  targetAmount?: number
  suggestedAmount?: number
}

export type CampaignFormErrors = Partial<Record<keyof CampaignFormValues, string>>

export const EMPTY_FORM_VALUES: CampaignFormValues = {
  name: '',
  description: '',
  startDate: '',
  endDate: '',
  targetAmount: undefined,
  suggestedAmount: undefined,
}

function isCalendarDate(value: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false
  const date = new Date(`${value}T00:00:00Z`)
  return !Number.isNaN(date.getTime()) && date.toISOString().slice(0, 10) === value
}

export function validateCampaign(values: CampaignFormValues): CampaignFormErrors {
  const errors: CampaignFormErrors = {}

  if (!values.name.trim()) errors.name = 'Vui lòng nhập tên đợt ủng hộ.'
  if (!isCalendarDate(values.startDate)) errors.startDate = 'Vui lòng chọn ngày bắt đầu.'
  if (!isCalendarDate(values.endDate)) {
    errors.endDate = 'Vui lòng chọn ngày kết thúc.'
  } else if (!errors.startDate && values.endDate < values.startDate) {
    errors.endDate = 'Ngày kết thúc phải sau hoặc bằng ngày bắt đầu.'
  }
  if (values.targetAmount !== undefined) {
    if (!Number.isInteger(values.targetAmount) || values.targetAmount <= 0) {
      errors.targetAmount = 'Mục tiêu phải là số nguyên dương.'
    }
  }
  if (values.suggestedAmount !== undefined) {
    if (!Number.isInteger(values.suggestedAmount) || values.suggestedAmount <= 0) {
      errors.suggestedAmount = 'Mức gợi ý phải là số nguyên dương.'
    }
  }
  return errors
}

export function toCampaignRequest(values: CampaignFormValues): CampaignRequest {
  return {
    name: values.name.trim(),
    ...(values.description.trim() ? { description: values.description.trim() } : {}),
    startDate: values.startDate,
    endDate: values.endDate,
    ...(values.targetAmount !== undefined ? { targetAmount: values.targetAmount } : {}),
    ...(values.suggestedAmount !== undefined ? { suggestedAmount: values.suggestedAmount } : {}),
  }
}
