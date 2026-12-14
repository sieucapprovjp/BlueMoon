import { describe, expect, it } from 'vitest'
import {
  EMPTY_NOTICE_FORM,
  toNoticeRequest,
  validateNotice,
  validateReason,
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
    readingFrom: 100,
    readingTo: 220,
    ...overrides,
  }
}

function internet(overrides: Partial<UtilityNoticeFormValues> = {}): UtilityNoticeFormValues {
  return form({
    utilityType: 'INTERNET',
    readingFrom: undefined,
    readingTo: undefined,
    ...overrides,
  })
}

describe('validateNotice', () => {
  it('accepts a complete metered notice and a complete internet notice without readings', () => {
    expect(validateNotice(form())).toEqual({})
    expect(validateNotice(internet())).toEqual({})
  })

  it('reports every missing required field', () => {
    expect(Object.keys(validateNotice(EMPTY_NOTICE_FORM)).sort()).toEqual([
      'amount',
      'apartmentId',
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

  it('limits the provider and reference lengths', () => {
    expect(validateNotice(form({ provider: 'x'.repeat(121) })).provider).toBeTruthy()
    expect(
      validateNotice(form({ providerReference: 'x'.repeat(129) })).providerReference,
    ).toBeTruthy()
  })

  it('requires both readings for electricity and water', () => {
    expect(validateNotice(form({ readingFrom: undefined, readingTo: undefined }))).toMatchObject({
      readingFrom: expect.any(String),
      readingTo: expect.any(String),
    })
    expect(validateNotice(form({ readingTo: undefined })).readingTo).toBeTruthy()
    expect(
      validateNotice(form({ utilityType: 'WATER', readingFrom: undefined })).readingFrom,
    ).toBeTruthy()
  })

  it('rejects descending, negative, and fractional readings', () => {
    expect(validateNotice(form({ readingFrom: 200, readingTo: 100 })).readingTo).toBeTruthy()
    expect(validateNotice(form({ readingFrom: -1, readingTo: 5 })).readingFrom).toBeTruthy()
    expect(validateNotice(form({ readingFrom: 1, readingTo: 2.5 })).readingTo).toBeTruthy()
    expect(validateNotice(form({ readingFrom: 1.5, readingTo: 2 })).readingFrom).toBeTruthy()
    expect(validateNotice(form({ readingFrom: 100, readingTo: 100 }))).toEqual({})
  })

  it('rejects readings for internet, which has no meter', () => {
    expect(validateNotice(internet({ readingFrom: 1, readingTo: 2 })).readingFrom).toBeTruthy()
  })
})

describe('toNoticeRequest', () => {
  it('builds the request, trimming text and omitting an empty reference', () => {
    expect(toNoticeRequest(form({ provider: ' EVN ', providerReference: ' ' }))).toEqual({
      apartmentId: 'apartment-1',
      utilityType: 'ELECTRICITY',
      serviceMonth: '2027-01-01',
      provider: 'EVN',
      amount: 850000,
      readingFrom: 100,
      readingTo: 220,
    })
  })

  it('keeps a trimmed provider reference', () => {
    expect(toNoticeRequest(form({ providerReference: ' INV-9 ' }))).toMatchObject({
      providerReference: 'INV-9',
    })
  })

  it('never sends readings for internet', () => {
    const request = toNoticeRequest(internet({ readingFrom: 1, readingTo: 2 }))
    expect(request).not.toHaveProperty('readingFrom')
    expect(request).not.toHaveProperty('readingTo')
  })
})

describe('validateReason', () => {
  it('requires a non-blank reason', () => {
    expect(validateReason('  ')).toBeTruthy()
    expect(validateReason('Sai số tiền')).toBeUndefined()
  })
})
