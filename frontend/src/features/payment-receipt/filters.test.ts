import { describe, expect, it } from 'vitest'
import {
  EMPTY_RECEIPT_FILTERS,
  hasActiveReceiptFilters,
  toReceiptListQuery,
  validateReceiptFilters,
} from './filters'

describe('receipt filters', () => {
  it('detects whether any filter is active', () => {
    expect(hasActiveReceiptFilters(EMPTY_RECEIPT_FILTERS)).toBe(false)
    expect(hasActiveReceiptFilters({ ...EMPTY_RECEIPT_FILTERS, status: 'REVERSED' })).toBe(true)
  })

  it('rejects an inverted date range', () => {
    expect(
      validateReceiptFilters({
        ...EMPTY_RECEIPT_FILTERS,
        paidFrom: '2027-02-01',
        paidTo: '2027-01-01',
      }).paidTo,
    ).toBeTruthy()
    expect(
      validateReceiptFilters({
        ...EMPTY_RECEIPT_FILTERS,
        paidFrom: '2027-01-01',
        paidTo: '2027-01-01',
      }),
    ).toEqual({})
  })

  it('builds a trimmed query with only the chosen filters', () => {
    expect(toReceiptListQuery(EMPTY_RECEIPT_FILTERS, 0, 20)).toEqual({
      page: 0,
      size: 20,
      sort: 'paidAt,desc',
    })
    expect(
      toReceiptListQuery(
        {
          receiptNumber: ' PAY-0001 ',
          paymentMethod: 'CASH',
          status: 'EFFECTIVE',
          paidFrom: '2027-01-01',
          paidTo: '2027-01-31',
        },
        1,
        20,
      ),
    ).toEqual({
      page: 1,
      size: 20,
      sort: 'paidAt,desc',
      receiptNumber: 'PAY-0001',
      paymentMethod: 'CASH',
      status: 'EFFECTIVE',
      paidFrom: '2027-01-01',
      paidTo: '2027-01-31',
    })
  })
})
