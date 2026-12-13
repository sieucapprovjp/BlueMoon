import { UUID_PATTERN } from './filters'
import type {
  TemporaryAbsenceRequest,
  TemporaryRecord,
  TemporaryRecordKind,
  TemporaryRecordUpdateFields,
  TemporaryResidenceRequest,
} from './types/temporaryRecord'

export interface TemporaryRecordFormValues {
  personId: string
  householdId: string
  apartmentId: string
  startDate: string
  expectedEndDate: string
  /** Absence `destination` or residence `previousLocation`. */
  place: string
  reason: string
}

export type TemporaryRecordFormErrors = Partial<Record<keyof TemporaryRecordFormValues, string>>

export const EMPTY_FORM_VALUES: TemporaryRecordFormValues = {
  personId: '',
  householdId: '',
  apartmentId: '',
  startDate: '',
  expectedEndDate: '',
  place: '',
  reason: '',
}

const ISO_DATE = /^\d{4}-\d{2}-\d{2}$/

function isCalendarDate(value: string): boolean {
  if (!ISO_DATE.test(value)) return false
  const parsed = new Date(`${value}T00:00:00Z`)
  return !Number.isNaN(parsed.getTime()) && parsed.toISOString().slice(0, 10) === value
}

// Client-side usability validation. The backend remains authoritative (membership
// and occupancy coverage, overlaps); these rules mirror the request-schema constraints.
export function validateTemporaryRecord(
  kind: TemporaryRecordKind,
  values: TemporaryRecordFormValues,
): TemporaryRecordFormErrors {
  const errors: TemporaryRecordFormErrors = {}

  if (!values.personId) errors.personId = 'Vui lòng chọn cư dân.'

  const householdId = values.householdId.trim()
  if (!householdId) {
    errors.householdId = 'Vui lòng chọn hộ.'
  } else if (!UUID_PATTERN.test(householdId)) {
    errors.householdId = 'Mã hộ phải là UUID hợp lệ.'
  }

  if (kind === 'residence' && !values.apartmentId) {
    errors.apartmentId = 'Vui lòng chọn căn hộ.'
  }

  if (!isCalendarDate(values.startDate)) errors.startDate = 'Vui lòng chọn ngày bắt đầu.'
  if (!isCalendarDate(values.expectedEndDate)) {
    errors.expectedEndDate = 'Vui lòng chọn ngày kết thúc dự kiến.'
  } else if (!errors.startDate && values.expectedEndDate <= values.startDate) {
    errors.expectedEndDate = 'Ngày kết thúc dự kiến phải sau ngày bắt đầu.'
  }

  if (!values.place.trim()) {
    errors.place = kind === 'absence' ? 'Vui lòng nhập nơi đến.' : 'Vui lòng nhập nơi ở trước đây.'
  }
  if (!values.reason.trim()) errors.reason = 'Vui lòng nhập lý do.'

  return errors
}

/** Call only after `validateTemporaryRecord` reported no errors. */
export function toAbsenceRequest(values: TemporaryRecordFormValues): TemporaryAbsenceRequest {
  return {
    personId: values.personId,
    householdId: values.householdId.trim(),
    startDate: values.startDate,
    expectedEndDate: values.expectedEndDate,
    destination: values.place.trim(),
    reason: values.reason.trim(),
  }
}

export function toResidenceRequest(values: TemporaryRecordFormValues): TemporaryResidenceRequest {
  return {
    personId: values.personId,
    householdId: values.householdId.trim(),
    apartmentId: values.apartmentId,
    startDate: values.startDate,
    expectedEndDate: values.expectedEndDate,
    previousLocation: values.place.trim(),
    reason: values.reason.trim(),
  }
}

export function validateEndDate(actualEndDate: string, startDate: string): string | undefined {
  if (!isCalendarDate(actualEndDate)) return 'Vui lòng chọn ngày kết thúc thực tế.'
  if (actualEndDate <= startDate) return 'Ngày kết thúc thực tế phải sau ngày bắt đầu.'
  return undefined
}

export interface TemporaryRecordEditValues {
  startDate: string
  expectedEndDate: string
  /** Absence `destination` or residence `previousLocation`. */
  place: string
  reason: string
}

export type TemporaryRecordEditErrors = Partial<Record<keyof TemporaryRecordEditValues, string>> & {
  form?: string
}

export function editValuesOf(record: TemporaryRecord): TemporaryRecordEditValues {
  return {
    startDate: record.startDate,
    expectedEndDate: record.expectedEndDate,
    place: 'destination' in record ? record.destination : record.previousLocation,
    reason: record.reason,
  }
}

/** Same field rules as registration, limited to the editable fields. */
export function validateTemporaryRecordEdit(
  kind: TemporaryRecordKind,
  values: TemporaryRecordEditValues,
  original: TemporaryRecordEditValues,
): TemporaryRecordEditErrors {
  const all = validateTemporaryRecord(kind, {
    ...EMPTY_FORM_VALUES,
    // Fixed on an existing record; placeholders keep the shared rules from reporting them.
    personId: 'fixed',
    householdId: '00000000-0000-0000-0000-000000000000',
    apartmentId: 'fixed',
    ...values,
  })
  const result: TemporaryRecordEditErrors = {}
  for (const field of ['startDate', 'expectedEndDate', 'place', 'reason'] as const) {
    if (all[field]) result[field] = all[field]
  }
  if (
    Object.keys(result).length === 0 &&
    Object.keys(changedFields(values, original)).length === 0
  ) {
    result.form = 'Chưa có thay đổi nào để lưu.'
  }
  return result
}

function changedFields(
  values: TemporaryRecordEditValues,
  original: TemporaryRecordEditValues,
): Partial<TemporaryRecordEditValues> {
  const changed: Partial<TemporaryRecordEditValues> = {}
  if (values.startDate !== original.startDate) changed.startDate = values.startDate
  if (values.expectedEndDate !== original.expectedEndDate) {
    changed.expectedEndDate = values.expectedEndDate
  }
  if (values.place.trim() !== original.place) changed.place = values.place.trim()
  if (values.reason.trim() !== original.reason) changed.reason = values.reason.trim()
  return changed
}

/** Sends only the fields the user changed. Call after `validateTemporaryRecordEdit` found no errors. */
export function toUpdateBody(
  kind: TemporaryRecordKind,
  values: TemporaryRecordEditValues,
  original: TemporaryRecordEditValues,
): TemporaryRecordUpdateFields & { destination?: string; previousLocation?: string } {
  const { place, ...rest } = changedFields(values, original)
  if (place === undefined) return rest
  return kind === 'absence' ? { ...rest, destination: place } : { ...rest, previousLocation: place }
}
