import {
  Alert,
  Button,
  FieldError,
  Form,
  Input,
  Label,
  ListBox,
  NumberField,
  Select,
  Table,
  TextField,
  buttonVariants,
} from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import type { MandatoryCharge } from '@/features/billing/types/billing'
import { FEE_CODE_LABELS } from '@/features/fee-rate/format'
import { PARKING_FEE_LABELS } from '@/features/parking-fee/format'
import type { ParkingCharge } from '@/features/parking-fee/types/parkingFee'
import { UTILITY_TYPE_LABELS } from '@/features/utility-charge/format'
import type { UtilityCharge } from '@/features/utility-charge/types/utilityCharge'
import { PersonPicker } from '@/components/pickers/PersonPicker'
import type { ApiError } from '@/lib/api/errors'
import { formatVnd } from '@/lib/format/currency'
import { formatMonth } from '@/lib/format/date'
import { FAMILY_OPTIONS, METHOD_OPTIONS } from '../format'
import type { ChargeFamily, PaymentMethod, PaymentReceiptRequest } from '../types/paymentReceipt'
import {
  EMPTY_RECEIPT_FORM,
  hasErrors,
  lineTotal,
  toReceiptRequest,
  validateReceipt,
  type ReceiptFormErrors,
  type ReceiptFormValues,
  type ReceiptLine,
} from '../validation'
import { ChargePicker } from './ChargePicker'
import { ParkingChargePicker } from './ParkingChargePicker'
import { UtilityChargePicker } from './UtilityChargePicker'

interface PaymentReceiptFormProps {
  initialMonth?: string
  isSubmitting: boolean
  serverError: ApiError | null
  onSubmit: (request: PaymentReceiptRequest) => void
}

export function PaymentReceiptForm({
  initialMonth,
  isSubmitting,
  serverError,
  onSubmit,
}: PaymentReceiptFormProps) {
  const [values, setValues] = useState<ReceiptFormValues>(EMPTY_RECEIPT_FORM)
  const [errors, setErrors] = useState<ReceiptFormErrors | null>(null)
  const [family, setFamily] = useState<ChargeFamily>('MANDATORY')

  const total = lineTotal(values.lines)
  const selectedIds = new Set(values.lines.map((line) => line.chargeId))
  const serverFieldErrors = serverError?.fieldErrors ?? {}
  const generalError =
    serverError && Object.keys(serverFieldErrors).length === 0 ? serverError.message : null

  function patch(changes: Partial<ReceiptFormValues>) {
    setValues((current) => ({ ...current, ...changes }))
  }

  function appendLine(line: ReceiptLine) {
    setValues((current) => ({ ...current, lines: [...current.lines, line] }))
  }

  function addMandatory(charge: MandatoryCharge) {
    appendLine({
      family: 'MANDATORY',
      chargeId: charge.id,
      apartmentCode: charge.apartmentCode,
      label: `${FEE_CODE_LABELS[charge.feeCode]} ${formatMonth(charge.billingMonth)}`,
      outstanding: charge.outstandingAmount,
      amount: charge.outstandingAmount,
    })
  }

  function addParking(charge: ParkingCharge) {
    appendLine({
      family: 'PARKING',
      chargeId: charge.id,
      apartmentCode: charge.apartmentCode,
      label: `${PARKING_FEE_LABELS[charge.feeCode]} ${charge.plateNumber} ${formatMonth(charge.billingMonth)}`,
      outstanding: charge.outstandingAmount,
      amount: charge.outstandingAmount,
    })
  }

  function addUtility(charge: UtilityCharge) {
    appendLine({
      family: 'UTILITY',
      chargeId: charge.id,
      apartmentCode: charge.apartmentCode,
      label: `${UTILITY_TYPE_LABELS[charge.utilityType]} ${formatMonth(charge.serviceMonth)}`,
      outstanding: charge.outstandingAmount,
      amount: charge.outstandingAmount,
    })
  }

  function patchLine(chargeId: string, amount: number | undefined) {
    setValues((current) => ({
      ...current,
      lines: current.lines.map((line) => (line.chargeId === chargeId ? { ...line, amount } : line)),
    }))
  }

  function removeLine(chargeId: string) {
    setValues((current) => ({
      ...current,
      lines: current.lines.filter((line) => line.chargeId !== chargeId),
    }))
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const next = validateReceipt(values)
    setErrors(next)
    if (hasErrors(next)) return
    onSubmit(toReceiptRequest(values))
  }

  return (
    <div className="flex flex-col gap-6">
      <section className="flex flex-col gap-4 rounded-xl border border-default p-4">
        <Select
          className="max-w-md"
          selectedKey={family}
          onSelectionChange={(key) => setFamily(String(key) as ChargeFamily)}
        >
          <Label>Loại khoản phí</Label>
          <Select.Trigger>
            <Select.Value />
            <Select.Indicator />
          </Select.Trigger>
          <Select.Popover>
            <ListBox>
              {FAMILY_OPTIONS.map((option) => (
                <ListBox.Item key={option.id} id={option.id} textValue={option.label}>
                  {option.label}
                </ListBox.Item>
              ))}
            </ListBox>
          </Select.Popover>
        </Select>
        {/* Only the chosen family's picker is mounted, so unused lists never fetch. */}
        {family === 'MANDATORY' ? (
          <ChargePicker
            initialMonth={initialMonth}
            selectedIds={selectedIds}
            onAdd={addMandatory}
          />
        ) : null}
        {family === 'PARKING' ? (
          <ParkingChargePicker
            initialMonth={initialMonth}
            selectedIds={selectedIds}
            onAdd={addParking}
          />
        ) : null}
        {family === 'UTILITY' ? (
          <UtilityChargePicker
            initialMonth={initialMonth}
            selectedIds={selectedIds}
            onAdd={addUtility}
          />
        ) : null}
      </section>

      <Form className="flex flex-col gap-5" onSubmit={handleSubmit}>
        <section className="flex w-full flex-col gap-3" aria-label="Các dòng của phiếu thu">
          <h2 className="text-lg font-medium">Các khoản trên phiếu thu</h2>
          {values.lines.length === 0 ? (
            <p className="text-default-500 text-sm">Chưa có khoản nào. Thêm khoản phí ở trên.</p>
          ) : (
            <Table>
              <Table.ScrollContainer>
                <Table.Content aria-label="Các dòng phân bổ của phiếu thu">
                  <Table.Header>
                    <Table.Column isRowHeader>Căn hộ</Table.Column>
                    <Table.Column>Khoản phí</Table.Column>
                    <Table.Column>Còn lại</Table.Column>
                    <Table.Column>Số tiền thu</Table.Column>
                    <Table.Column>Thao tác</Table.Column>
                  </Table.Header>
                  <Table.Body>
                    {values.lines.map((line) => (
                      <Table.Row key={line.chargeId} id={line.chargeId}>
                        <Table.Cell>{line.apartmentCode}</Table.Cell>
                        <Table.Cell>{line.label}</Table.Cell>
                        <Table.Cell>{formatVnd(line.outstanding)}</Table.Cell>
                        <Table.Cell>
                          <NumberField
                            aria-label={`Số tiền thu ${line.apartmentCode} ${line.label}`}
                            value={line.amount}
                            onChange={(amount) =>
                              patchLine(line.chargeId, Number.isNaN(amount) ? undefined : amount)
                            }
                            minValue={0}
                            isInvalid={Boolean(errors?.lineAmounts[line.chargeId])}
                          >
                            <NumberField.Group>
                              <NumberField.Input />
                            </NumberField.Group>
                            <FieldError>{errors?.lineAmounts[line.chargeId]}</FieldError>
                          </NumberField>
                        </Table.Cell>
                        <Table.Cell>
                          <Button
                            size="sm"
                            variant="danger-soft"
                            aria-label={`Bỏ ${line.apartmentCode} ${line.label}`}
                            onPress={() => removeLine(line.chargeId)}
                          >
                            Bỏ
                          </Button>
                        </Table.Cell>
                      </Table.Row>
                    ))}
                  </Table.Body>
                </Table.Content>
              </Table.ScrollContainer>
            </Table>
          )}
          {errors?.lines ? <p className="text-sm text-danger">{errors.lines}</p> : null}
          <p className="text-lg font-semibold" aria-live="polite">
            Tổng phiếu thu: {formatVnd(total)}
          </p>
        </section>

        <div className="grid w-full gap-4 sm:grid-cols-2">
          <TextField
            value={values.payerName}
            onChange={(payerName) => patch({ payerName })}
            isInvalid={Boolean(errors?.payerName ?? serverFieldErrors.payerName)}
            isRequired
          >
            <Label>Người nộp tiền</Label>
            <Input />
            <FieldError>{errors?.payerName ?? serverFieldErrors.payerName}</FieldError>
          </TextField>

          <Select
            selectedKey={values.paymentMethod}
            onSelectionChange={(key) => patch({ paymentMethod: String(key) as PaymentMethod })}
          >
            <Label>Hình thức thanh toán</Label>
            <Select.Trigger>
              <Select.Value />
              <Select.Indicator />
            </Select.Trigger>
            <Select.Popover>
              <ListBox>
                {METHOD_OPTIONS.map((option) => (
                  <ListBox.Item key={option.id} id={option.id} textValue={option.label}>
                    {option.label}
                  </ListBox.Item>
                ))}
              </ListBox>
            </Select.Popover>
          </Select>

          <TextField
            value={values.paymentReference}
            onChange={(paymentReference) => patch({ paymentReference })}
            isInvalid={Boolean(errors?.paymentReference ?? serverFieldErrors.paymentReference)}
          >
            <Label>Mã tham chiếu (không bắt buộc)</Label>
            <Input />
            <FieldError>
              {errors?.paymentReference ?? serverFieldErrors.paymentReference}
            </FieldError>
          </TextField>

          <TextField value={values.note} onChange={(note) => patch({ note })}>
            <Label>Ghi chú (không bắt buộc)</Label>
            <Input />
          </TextField>
        </div>

        <div className="w-full max-w-xl">
          <PersonPicker
            label="Liên kết cư dân (không bắt buộc)"
            value={values.payerPersonId}
            onChange={(payerPersonId) => patch({ payerPersonId })}
            emptyLabel="Không liên kết"
            activeOnly
          />
        </div>

        {generalError ? (
          <Alert status="danger">
            <Alert.Content>
              <Alert.Description>{generalError}</Alert.Description>
            </Alert.Content>
          </Alert>
        ) : null}

        <div className="flex flex-wrap gap-2">
          <Button type="submit" variant="primary" isDisabled={isSubmitting}>
            {isSubmitting ? 'Đang lưu…' : 'Lập phiếu thu'}
          </Button>
          <Link to="/payment-receipts" className={buttonVariants({ variant: 'ghost' })}>
            Hủy
          </Link>
        </div>
      </Form>
    </div>
  )
}
