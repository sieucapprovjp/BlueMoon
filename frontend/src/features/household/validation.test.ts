import { describe, expect, it } from 'vitest'
import { toCreateRequest, validateCreateHousehold } from './validation'

describe('household validation', () => {
  it('requires a head and a start date that is not in the future', () => {
    const empty = { headPersonId: '', startDate: '', memberPersonIds: [] }
    expect(validateCreateHousehold(empty, '2026-11-10')).toEqual({
      headPersonId: 'Vui lòng chọn chủ hộ.',
      startDate: 'Vui lòng chọn ngày bắt đầu.',
    })
    expect(
      validateCreateHousehold(
        { ...empty, headPersonId: 'p1', startDate: '2026-11-11' },
        '2026-11-10',
      ).startDate,
    ).toBe('Ngày bắt đầu không được sau hôm nay.')
  })

  it('rejects duplicate members', () => {
    const errors = validateCreateHousehold(
      { headPersonId: 'p1', startDate: '2026-11-01', memberPersonIds: ['p2', 'p2'] },
      '2026-11-10',
    )
    expect(errors.memberPersonIds).toBe('Thành viên bị chọn trùng.')
  })

  it('builds a request without blank, duplicate or head members', () => {
    expect(
      toCreateRequest({
        headPersonId: 'p1',
        startDate: '2026-11-01',
        memberPersonIds: ['p2', '', 'p1', 'p2'],
      }),
    ).toEqual({ headPersonId: 'p1', startDate: '2026-11-01', memberPersonIds: ['p2'] })
    expect(
      toCreateRequest({ headPersonId: 'p1', startDate: '2026-11-01', memberPersonIds: [] }),
    ).toEqual({ headPersonId: 'p1', startDate: '2026-11-01' })
  })
})
