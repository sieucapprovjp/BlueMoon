import { describe, expect, it } from 'vitest'
import { isBusinessDate, isUuid } from './relationships'
import { EMPTY_FILTERS, hasActiveFilters, toListQuery, validateFilters } from './filters'

describe('apartment relationship validation', () => {
  const id = '019ac400-0000-7000-8000-000000000001'
  it('validates UUIDs and exact calendar dates', () => {
    expect(isUuid(id)).toBe(true)
    expect(isUuid('owner-1')).toBe(false)
    expect(isBusinessDate('2026-02-28')).toBe(true)
    expect(isBusinessDate('2026-02-30')).toBe(false)
    expect(isBusinessDate('2026-2-3')).toBe(false)
  })
  it('serializes both relationship filters and trims input', () => {
    const filters = { ...EMPTY_FILTERS, ownerId: ' ' + id + ' ', householdId: id }
    expect(hasActiveFilters(filters)).toBe(true)
    expect(validateFilters(filters)).toBeNull()
    expect(toListQuery(filters, 0, 20)).toEqual({ page: 0, size: 20, ownerId: id, householdId: id })
    expect(toListQuery({ ...EMPTY_FILTERS, ownerId: ' ', householdId: '' }, 0, 20)).toEqual({
      page: 0,
      size: 20,
    })
  })
  it('rejects invalid relationship filters', () => {
    expect(validateFilters({ ...EMPTY_FILTERS, ownerId: 'x' })).toBe(
      'Mã chủ sở hữu phải là UUID hợp lệ.',
    )
    expect(validateFilters({ ...EMPTY_FILTERS, householdId: 'x' })).toBe(
      'Mã hộ gia đình phải là UUID hợp lệ.',
    )
  })
})
