import { describe, expect, it } from 'vitest'
import { EMPTY_FILTERS, hasActiveFilters, toListQuery, validateFilters } from './filters'

const HOUSEHOLD = '019ac400-0000-7000-8000-000000000002'

describe('temporary record filters', () => {
  it('reports whether any filter is active', () => {
    expect(hasActiveFilters(EMPTY_FILTERS)).toBe(false)
    expect(hasActiveFilters({ ...EMPTY_FILTERS, status: 'ENDED' })).toBe(true)
    expect(hasActiveFilters({ ...EMPTY_FILTERS, dateTo: '2026-12-01' })).toBe(true)
  })

  it('omits empty filters from the query', () => {
    expect(toListQuery(EMPTY_FILTERS, 0, 20)).toEqual({ page: 0, size: 20 })
  })

  it('maps populated filters and trims the household id', () => {
    expect(
      toListQuery(
        {
          personId: 'p-1',
          householdId: ` ${HOUSEHOLD} `,
          status: 'CANCELLED',
          dateFrom: '2026-11-01',
          dateTo: '2026-12-01',
        },
        3,
        20,
      ),
    ).toEqual({
      page: 3,
      size: 20,
      personId: 'p-1',
      householdId: HOUSEHOLD,
      status: 'CANCELLED',
      dateFrom: '2026-11-01',
      dateTo: '2026-12-01',
    })
  })

  it('rejects a malformed household id and an inverted date range', () => {
    expect(validateFilters({ ...EMPTY_FILTERS, householdId: 'not-a-uuid' }).householdId).toBe(
      'Mã hộ phải là UUID hợp lệ.',
    )
    expect(
      validateFilters({ ...EMPTY_FILTERS, dateFrom: '2026-12-01', dateTo: '2026-12-01' }).dateTo,
    ).toBeDefined()
    expect(
      validateFilters({ ...EMPTY_FILTERS, householdId: HOUSEHOLD, dateFrom: '2026-11-01' }),
    ).toEqual({})
  })
})
