import { describe, expect, it } from 'vitest'
import {
  EMPTY_NOTICE_FORM,
  toNoticeRequest,
  validateNotice,
  validateVoidReason,
  type UtilityNoticeFormValues,
} from './validation'

function form(overrides: Partial<UtilityNoticeFormValues> = {}): UtilityNoticeFormValues {
  return {
    ...EMPTY_NOTICE_FORM,
    apartmentId: 'apartment-1',
    utilityType: 'ELECTRICITY',
    serviceMonth: '2027-01-01',
    provider: 'EVN',
    amount: 850000,
    dueDate: '2027-02-10',
    ...overrides,
  }
}

describe('validateNotice', () => {
  it('accepts a complete notice without readings', () => {
    expect(validateNotice(form())).toEqual({})
  })

  it('reports every missing required field', () => {
    expect(Object.keys(validateNotice(EMPTY_NOTICE_FORM)).sort()).toEqual([
      'amount',
      'apartmentId',
      'dueDate',
      'provider',
      'serviceMonth',
      'utilityType',
    ])
  })

  it('requires a positive whole VND amount and a first-of-month service month', () => {
    expect(validateNotice(form({ amount: 0 })).amount).toBeTruthy()
    expect(validateNotice(form({ amount: 100.5 })).amount).toBeTruthy()
    expect(validateNotice(form({ serviceMonth: '2027-01-20' })).serviceMonth).toBeTruthy()
  })

  it('does not accept a due date before the service month', () => {
    expect(validateNotice(form({ dueDate: '2026-12-31' })).dueDate).toBeTruthy()
  })

  it('accepts readings given as a pair and rejects half a pair', () => {
    expect(validateNotice(form({ readingFrom: 100, readingTo: 250.5 }))).toEqual({})
    expect(validateNotice(form({ readingFrom: 100 })).readingTo).toBeTruthy()
    expect(validateNotice(form({ readingTo: 100 })).readingTo).toBeTruthy()
  })

  it('rejects descending, negative, and over-precise readings', () => {
    expect(validateNotice(form({ readingFrom: 200, readingTo: 100 })).readingTo).toBeTruthy()
    expect(validateNotice(form({ readingFrom: -1, readingTo: 5 })).readingFrom).toBeTruthy()
    expect(validateNotice(form({ readingFrom: 1, readingTo: 2.0001 })).readingFrom).toBeTruthy()
  })

  it('rejects readings for internet, which has no meter', () => {
    expect(
      validateNotice(form({ utilityType: 'INTERNET', readingFrom: 1, readingTo: 2 })).readingFrom,
    ).toBeTruthy()
  })
})

describe('toNoticeRequest', () => {
  it('builds the request, trimming text and omitting empty optionals', () => {
    expect(toNoticeRequest(form({ provider: ' EVN ', providerReference: ' ' }))).toEqual({
      apartmentId: 'apartment-1',
      utilityType: 'ELECTRICITY',
      serviceMonth: '2027-01-01',
      provider: 'EVN',
      amountVnd: 850000,
      dueDate: '2027-02-10',
    })
  })

  it('includes readings for metered types and the replaced notice id', () => {
    const request = toNoticeRequest(
      form({ providerReference: 'INV-9', readingFrom: 100, readingTo: 220 }),
      'notice-0',
    )
    expect(request).toMatchObject({
      providerReference: 'INV-9',
      readingFrom: 100,
      readingTo: 220,
      replacesNoticeId: 'notice-0',
    })
  })

  it('never sends readings for internet', () => {
    const request = toNoticeRequest(form({ utilityType: 'INTERNET', readingFrom: 1, readingTo: 2 }))
    expect(request).not.toHaveProperty('readingFrom')
    expect(request).not.toHaveProperty('readingTo')
  })
})

describe('validateVoidReason', () => {
  it('requires a non-blank reason', () => {
    expect(validateVoidReason('  ')).toBeTruthy()
    expect(validateVoidReason('Sai số tiền')).toBeUndefined()
  })
})
