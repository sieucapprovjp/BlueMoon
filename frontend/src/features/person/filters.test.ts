import { describe, expect, it } from 'vitest'
import { hasActiveFilters, toListQuery, type PersonFilters } from './filters'

const empty: PersonFilters = {
  q: '',
  nationalId: '',
  email: '',
  phone: '',
  status: 'ALL',
}

describe('person filters', () => {
  it('reports no active filters for empty state', () => {
    expect(hasActiveFilters(empty)).toBe(false)
  })

  it('detects an active q filter', () => {
    expect(hasActiveFilters({ ...empty, q: 'nguyen' })).toBe(true)
  })

  it('detects an active nationalId filter', () => {
    expect(hasActiveFilters({ ...empty, nationalId: '001092001234' })).toBe(true)
  })

  it('detects an active email filter', () => {
    expect(hasActiveFilters({ ...empty, email: 'a@example.com' })).toBe(true)
  })

  it('detects an active phone filter', () => {
    expect(hasActiveFilters({ ...empty, phone: '0912345678' })).toBe(true)
  })

  it('detects an active status filter', () => {
    expect(hasActiveFilters({ ...empty, status: 'ACTIVE' })).toBe(true)
    expect(hasActiveFilters({ ...empty, status: 'ARCHIVED' })).toBe(true)
  })

  it('converts ALL status to no status param in query', () => {
    const query = toListQuery({ ...empty, status: 'ALL' }, 0, 20)
    expect(query.status).toBeUndefined()
  })

  it('includes status when not ALL', () => {
    expect(toListQuery({ ...empty, status: 'ACTIVE' }, 0, 20).status).toBe('ACTIVE')
    expect(toListQuery({ ...empty, status: 'ARCHIVED' }, 0, 20).status).toBe('ARCHIVED')
  })

  it('trims and includes non-empty filters only', () => {
    const query = toListQuery(
      { q: ' nguyen ', nationalId: ' 001092001234 ', email: '', phone: '', status: 'ALL' },
      2,
      20,
    )
    expect(query).toEqual({ page: 2, size: 20, q: 'nguyen', nationalId: '001092001234' })
  })

  it('resets page correctly when converting to list query', () => {
    const query = toListQuery(empty, 5, 20)
    expect(query.page).toBe(5)
    expect(query.size).toBe(20)
  })
})
