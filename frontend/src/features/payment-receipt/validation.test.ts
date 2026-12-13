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
