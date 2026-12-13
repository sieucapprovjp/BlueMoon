import { describe, expect, it } from 'vitest'
import { EMPTY_CHARGE_FILTERS, toChargeQuery } from './filters'

describe('charge filters', () => {
  it('sends only the filters that were chosen', () => {
    expect(toChargeQuery(EMPTY_CHARGE_FILTERS, 0)).toEqual({
      page: 0,
      size: 20,
      sort: 'apartmentCode,asc',
    })
    expect(
      toChargeQuery(
        { billingMonth: '2027-01-01', feeCode: 'SERVICE_FEE', paymentStatus: 'OVERDUE' },
        2,
      ),
    ).toEqual({
      page: 2,
      size: 20,
      sort: 'apartmentCode,asc',
      billingMonth: '2027-01-01',
      feeCode: 'SERVICE_FEE',
      paymentStatus: 'OVERDUE',
    })
  })
})
