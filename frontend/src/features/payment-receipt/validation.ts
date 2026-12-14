import type {
  ChargeFamily,
  PaymentAllocationRequest,
  PaymentMethod,
  PaymentReceiptRequest,
} from './types/paymentReceipt'

export interface ReceiptLine {
  /** Defaults to MANDATORY, the only family before v2.0. */
  family?: ChargeFamily
  chargeId: string
  apartmentCode: string
  label: string
  outstanding: number
  amount?: number
}

export interface ReceiptFormValues {
  paymentMethod: PaymentMethod
  paymentReference: string
  payerName: string
  payerPersonId: string
  note: string
  lines: ReceiptLine[]
}

export const EMPTY_RECEIPT_FORM: ReceiptFormValues = {
  paymentMethod: 'CASH',
  paymentReference: '',
  payerName: '',
  payerPersonId: '',
  note: '',
  lines: [],
}

export interface ReceiptFormErrors {
  payerName?: string
  paymentReference?: string
  lines?: string
  /** Per-line messages keyed by charge id. */
  lineAmounts: Record<string, string>
}

export function lineTotal(lines: ReceiptLine[]): number {
  return lines.reduce((sum, line) => sum + (line.amount ?? 0), 0)
}

export function validateReceipt(values: ReceiptFormValues): ReceiptFormErrors {
  const errors: ReceiptFormErrors = { lineAmounts: {} }
  if (!values.payerName.trim()) errors.payerName = 'Nhập tên người nộp.'
  if (values.paymentReference.length > 128) {
    errors.paymentReference = 'Mã tham chiếu tối đa 128 ký tự.'
  }
  if (values.lines.length === 0) {
    errors.lines = 'Thêm ít nhất một khoản phí vào phiếu thu.'
  }
  for (const line of values.lines) {
    const amount = line.amount
    if (amount === undefined || !Number.isInteger(amount) || amount < 1) {
      errors.lineAmounts[line.chargeId] = 'Số tiền phải là số nguyên VND lớn hơn 0.'
    } else if (amount > line.outstanding) {
      errors.lineAmounts[line.chargeId] = 'Không được thu vượt số còn lại của khoản phí.'
    }
  }
  return errors
}

export function hasErrors(errors: ReceiptFormErrors): boolean {
  return (
    Boolean(errors.payerName ?? errors.paymentReference ?? errors.lines) ||
    Object.keys(errors.lineAmounts).length > 0
  )
}

export function toReceiptRequest(values: ReceiptFormValues): PaymentReceiptRequest {
  const reference = values.paymentReference.trim()
  const note = values.note.trim()
  return {
    totalAmount: lineTotal(values.lines),
    paymentMethod: values.paymentMethod,
    payerName: values.payerName.trim(),
    ...(reference ? { paymentReference: reference } : {}),
    ...(values.payerPersonId ? { payerPersonId: values.payerPersonId } : {}),
    ...(note ? { note } : {}),
    allocations: values.lines.map(toAllocationRequest),
  }
}

export function toAllocationRequest(line: ReceiptLine): PaymentAllocationRequest {
  const amount = line.amount ?? 0
  switch (line.family ?? 'MANDATORY') {
    case 'PARKING':
      return { parkingChargeId: line.chargeId, amount }
    case 'UTILITY':
      return { utilityChargeId: line.chargeId, amount }
    default:
      return { mandatoryChargeId: line.chargeId, amount }
  }
}
