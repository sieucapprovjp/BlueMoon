import { describe, expect, it } from 'vitest'
import { EMPTY_FILTERS, hasActiveFilters, toListQuery, validateFilters } from './filters'

describe('apartment filters', () => {
  it('treats empty filters as inactive', () => {
    expect(hasActiveFilters(EMPTY_FILTERS)).toBe(false)
  })

  it('detects any active filter', () => {
    expect(hasActiveFilters({ ...EMPTY_FILTERS, code: 'a1' })).toBe(true)
    expect(hasActiveFilters({ ...EMPTY_FILTERS, floor: 3 })).toBe(true)
    expect(hasActiveFilters({ ...EMPTY_FILTERS, status: 'RETIRED' })).toBe(true)
    expect(hasActiveFilters({ ...EMPTY_FILTERS, minArea: 40 })).toBe(true)
  })

  it('omits empty filters and trims the code', () => {
    expect(toListQuery({ ...EMPTY_FILTERS, code: '  a101 ' }, 2, 20)).toEqual({
      page: 2,
      size: 20,
      code: 'a101',
    })
  })

  it('passes every populated filter to the query', () => {
    expect(
      toListQuery({ code: 'B2', floor: 5, status: 'ACTIVE', minArea: 30, maxArea: 90 }, 0, 20),
    ).toEqual({
      page: 0,
      size: 20,
      code: 'B2',
      floor: 5,
      status: 'ACTIVE',
      minArea: 30,
      maxArea: 90,
    })
  })

  it('never sends the UI-only ALL status', () => {
    expect(toListQuery({ ...EMPTY_FILTERS, status: 'ALL' }, 0, 20)).not.toHaveProperty('status')
  })

  it('rejects an inverted area range', () => {
    expect(validateFilters({ ...EMPTY_FILTERS, minArea: 80, maxArea: 40 })).toBe(
      'Diện tích tối thiểu không được lớn hơn diện tích tối đa.',
    )
    expect(validateFilters({ ...EMPTY_FILTERS, minArea: 40, maxArea: 80 })).toBeNull()
    expect(validateFilters({ ...EMPTY_FILTERS, minArea: 40 })).toBeNull()
  })
})
