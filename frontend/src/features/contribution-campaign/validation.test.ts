import { describe, expect, it } from 'vitest'
import { toCampaignRequest, validateCampaign, type CampaignFormValues } from './validation'

const VALID: CampaignFormValues = {
  name: '  Quỹ vì người nghèo  ',
  description: '  Ủng hộ  ',
  startDate: '2027-01-01',
  endDate: '2027-03-31',
  targetAmount: 50000000,
  suggestedAmount: 100000,
}

describe('contribution campaign validation', () => {
  it('accepts a complete campaign and a minimal one', () => {
    expect(validateCampaign(VALID)).toEqual({})
    expect(
      validateCampaign({
        name: 'Quỹ',
        description: '',
        startDate: '2027-01-01',
        endDate: '2027-01-01',
        targetAmount: undefined,
        suggestedAmount: undefined,
      }),
    ).toEqual({})
  })

  it('requires a name and valid ordered dates', () => {
    expect(validateCampaign({ ...VALID, name: '   ' }).name).toBeDefined()
    expect(validateCampaign({ ...VALID, startDate: '' }).startDate).toBeDefined()
    expect(validateCampaign({ ...VALID, endDate: '2027-02-30' }).endDate).toBeDefined()
    expect(
      validateCampaign({ ...VALID, startDate: '2027-03-31', endDate: '2027-01-01' }).endDate,
    ).toBeDefined()
  })

  it('requires positive whole amounts when supplied', () => {
    expect(validateCampaign({ ...VALID, targetAmount: 0 }).targetAmount).toBeDefined()
    expect(validateCampaign({ ...VALID, suggestedAmount: -1 }).suggestedAmount).toBeDefined()
    expect(validateCampaign({ ...VALID, targetAmount: 1.5 }).targetAmount).toBeDefined()
  })

  it('builds a trimmed request and omits blank optional fields', () => {
    expect(toCampaignRequest(VALID)).toEqual({
      name: 'Quỹ vì người nghèo',
      description: 'Ủng hộ',
      startDate: '2027-01-01',
      endDate: '2027-03-31',
      targetAmount: 50000000,
      suggestedAmount: 100000,
    })
    expect(
      toCampaignRequest({
        ...VALID,
        description: '   ',
        targetAmount: undefined,
        suggestedAmount: undefined,
      }),
    ).toEqual({
      name: 'Quỹ vì người nghèo',
      startDate: '2027-01-01',
      endDate: '2027-03-31',
    })
  })
})
