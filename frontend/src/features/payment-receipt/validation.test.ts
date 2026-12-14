import { describe, expect, it } from 'vitest'
import {
  EMPTY_RECEIPT_FORM,
  hasErrors,
  lineTotal,
  toReceiptRequest,
  validateReceipt,
  type ReceiptFormValues,
  type ReceiptLine,
} from './validation'

function line(id: string, outstanding: number, amount?: number): ReceiptLine {
  return { chargeId: id, apartmentCode: 'A-0101', label: 'Phí dịch vụ', outstanding, amount }
}

function values(overrides: Partial<ReceiptFormValues> = {}): ReceiptFormValues {
  return {
    ...EMPTY_RECEIPT_FORM,
    payerName: '  Nguyễn Văn An ',
    lines: [line('c1', 125501, 100000), line('c2', 350700, 350700)],
    ...overrides,
  }
}

describe('receipt validation', () => {
  it('accepts a partial and a full allocation', () => {
    expect(hasErrors(validateReceipt(values()))).toBe(false)
  })

  it('requires a payer and at least one line', () => {
    const errors = validateReceipt(values({ payerName: '   ', lines: [] }))
    expect(errors.payerName).toBeTruthy()
    expect(errors.lines).toBeTruthy()
    expect(hasErrors(errors)).toBe(true)
  })

  it('rejects amounts that are missing, fractional, zero, or above the outstanding balance', () => {
    const errors = validateReceipt(
      values({
        lines: [
          line('missing', 100, undefined),
          line('fraction', 100, 10.5),
          line('zero', 100, 0),
          line('over', 100, 101),
          line('exact', 100, 100),
        ],
      }),
    )
    expect(Object.keys(errors.lineAmounts).sort()).toEqual(['fraction', 'missing', 'over', 'zero'])
  })

  it('builds the request from trimmed values and the sum of the lines', () => {
    const request = toReceiptRequest(
      values({ paymentMethod: 'BANK_TRANSFER', paymentReference: ' FT27 ', note: '  ' }),
    )
    expect(request).toEqual({
      totalAmount: 450700,
      paymentMethod: 'BANK_TRANSFER',
      payerName: 'Nguyễn Văn An',
      paymentReference: 'FT27',
      allocations: [
        { mandatoryChargeId: 'c1', amount: 100000 },
        { mandatoryChargeId: 'c2', amount: 350700 },
      ],
    })
    expect(lineTotal(values().lines)).toBe(450700)
  })
})

describe('multi-family receipt lines', () => {
  it('maps each line to the id field of its charge family', () => {
    const request = toReceiptRequest(
      values({
        lines: [
          { ...line('m1', 100000, 100000), family: 'MANDATORY' },
          { ...line('p1', 70000, 70000), family: 'PARKING' },
          { ...line('u1', 180000, 90000), family: 'UTILITY' },
        ],
      }),
    )

    expect(request.totalAmount).toBe(260000)
    expect(request.allocations).toEqual([
      { mandatoryChargeId: 'm1', amount: 100000 },
      { parkingChargeId: 'p1', amount: 70000 },
      { utilityChargeId: 'u1', amount: 90000 },
    ])
  })

  it('sets exactly one charge id per allocation', () => {
    for (const family of ['MANDATORY', 'PARKING', 'UTILITY'] as const) {
      const [allocation] = toReceiptRequest(
        values({ lines: [{ ...line('x', 10, 10), family }] }),
      ).allocations
      const ids = Object.keys(allocation!).filter((key) => key.endsWith('ChargeId'))
      expect(ids).toHaveLength(1)
    }
  })

  it('applies the over-collection guard to every family', () => {
    const errors = validateReceipt(
      values({
        lines: [
          { ...line('p1', 70000, 70001), family: 'PARKING' },
          { ...line('u1', 180000, 180000), family: 'UTILITY' },
        ],
      }),
    )
    expect(Object.keys(errors.lineAmounts)).toEqual(['p1'])
  })
})
