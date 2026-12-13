import { describe, expect, it } from 'vitest'
import {
  EMPTY_CONTRIBUTION_FORM,
  toContributionRequest,
  validateContribution,
  type ContributionFormValues,
} from './validation'

function values(overrides: Partial<ContributionFormValues> = {}): ContributionFormValues {
  return {
    ...EMPTY_CONTRIBUTION_FORM,
    campaignId: 'campaign-1',
    householdId: 'household-1',
    amount: 200000,
    payerName: ' Trần Thị Bình ',
    ...overrides,
  }
}

describe('contribution validation', () => {
  it('accepts a complete contribution', () => {
    expect(validateContribution(values())).toEqual({})
  })

  it('requires campaign, household, payer, and a positive whole amount', () => {
    const errors = validateContribution(
      values({ campaignId: '', householdId: '', payerName: ' ', amount: 0 }),
    )
    expect(Object.keys(errors).sort()).toEqual(['amount', 'campaignId', 'householdId', 'payerName'])
    expect(validateContribution(values({ amount: 10.5 })).amount).toBeTruthy()
    expect(validateContribution(values({ amount: undefined })).amount).toBeTruthy()
  })

  it('builds a trimmed request and omits empty optional fields', () => {
    expect(toContributionRequest(values({ paymentReference: ' ', note: '' }))).toEqual({
      campaignId: 'campaign-1',
      householdId: 'household-1',
      amount: 200000,
      paymentMethod: 'CASH',
      payerName: 'Trần Thị Bình',
    })
  })
})
