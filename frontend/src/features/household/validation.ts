// Usability checks only; the backend stays authoritative for every household rule.
export interface CreateHouseholdValues {
  headPersonId: string
  startDate: string
  memberPersonIds: string[]
}

export interface CreateHouseholdErrors {
  headPersonId?: string
  startDate?: string
  memberPersonIds?: string
}

export const EMPTY_CREATE_VALUES: CreateHouseholdValues = {
  headPersonId: '',
  startDate: '',
  memberPersonIds: [],
}

export function validateCreateHousehold(
  values: CreateHouseholdValues,
  today: string,
): CreateHouseholdErrors {
  const errors: CreateHouseholdErrors = {}
  if (!values.headPersonId) errors.headPersonId = 'Vui lòng chọn chủ hộ.'
  if (!values.startDate) errors.startDate = 'Vui lòng chọn ngày bắt đầu.'
  else if (values.startDate > today) errors.startDate = 'Ngày bắt đầu không được sau hôm nay.'
  const members = values.memberPersonIds.filter(Boolean)
  if (new Set(members).size !== members.length) errors.memberPersonIds = 'Thành viên bị chọn trùng.'
  return errors
}

export function toCreateRequest(values: CreateHouseholdValues) {
  const memberPersonIds = [...new Set(values.memberPersonIds.filter(Boolean))].filter(
    (id) => id !== values.headPersonId,
  )
  return {
    headPersonId: values.headPersonId,
    startDate: values.startDate,
    ...(memberPersonIds.length > 0 ? { memberPersonIds } : {}),
  }
}

export function todayInBuildingZone(now: Date = new Date()): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(now)
}
