import {
  Alert,
  Button,
  Chip,
  FieldError,
  Form,
  Input,
  Label,
  Table,
  TextField,
  Toast,
  buttonVariants,
} from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { FEE_CODE_LABELS } from '@/features/fee-rate/format'
import { toApiError } from '@/lib/api/errors'
import { formatVnd } from '@/lib/format/currency'
import { formatDate, formatMonth } from '@/lib/format/date'
import { formatArea } from '@/lib/format/number'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { WARNING_LABELS } from '../format'
import { useBillingPreview, useConfirmBillingCycle } from '../queries/billingQueries'
import type { BillingCycle } from '../types/billing'
import { validateDueDate, validateMonth } from '../validation'

const APARTMENT_PREVIEW_LIMIT = 50

/** Three steps: choose the month, review the computed preview, confirm with a due date. */
export function BillingWizardPage() {
  const [monthInput, setMonthInput] = useState('')
  const [month, setMonth] = useState<string | undefined>()
  const [dueDate, setDueDate] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [confirmed, setConfirmed] = useState<BillingCycle | null>(null)

  const preview = useBillingPreview(month)
  const confirm = useConfirmBillingCycle()

  const monthError = validateMonth(monthInput)
  const dueError = month ? validateDueDate(dueDate, month) : undefined
  const blockingWarnings = (preview.data?.warnings ?? []).filter(
    (warning) => warning.code === 'APARTMENT_WITHOUT_OWNER',
  )

  function startPreview() {
    setShowErrors(true)
    if (monthError) return
    setMonth(monthInput)
    setDueDate('')
    setShowErrors(false)
  }

  function submit() {
    setShowErrors(true)
    if (!month || dueError || blockingWarnings.length > 0) return
    confirm.mutate(
      { month, dueDate },
      {
        onSuccess: (cycle) => {
          setConfirmed(cycle)
          Toast.toast.success('Đã chốt kỳ thu phí.')
        },
      },
    )
  }

  if (confirmed) {
    const reused = month ? confirmed.dueDate !== dueDate : false
    return (
      <div className="flex flex-col gap-6 p-6">
        <header className="flex flex-col gap-1">
          <h1 className="text-2xl font-semibold">Đã chốt kỳ thu phí</h1>
          <p className="text-default-500">
            Tháng {formatMonth(confirmed.billingMonth)} · hạn nộp {formatDate(confirmed.dueDate)} ·{' '}
            {confirmed.chargeCount} khoản phí · tổng {formatVnd(confirmed.totalAmountDue)}
          </p>
        </header>
        {reused ? (
          <Alert status="warning">
            <Alert.Content>
              <Alert.Description>
                Tháng này đã được chốt trước đó nên hệ thống giữ nguyên kỳ cũ và hạn nộp ban đầu;
                không tạo thêm khoản phí.
              </Alert.Description>
            </Alert.Content>
          </Alert>
        ) : null}
        <div className="flex gap-2">
          <Link to="/charges" className={buttonVariants({ variant: 'primary' })}>
            Xem khoản phí
          </Link>
          <Link to="/billing" className={buttonVariants({ variant: 'secondary' })}>
            Về danh sách kỳ thu
          </Link>
        </div>
      </div>
    )
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-col gap-1">
        <h1 className="text-2xl font-semibold">Chốt kỳ thu mới</h1>
        <p className="text-default-500">
          Bước {month ? '2/2: xem trước và chốt kỳ' : '1/2: chọn tháng thu phí'}. Chủ sở hữu vào
          ngày đầu tháng là người phải nộp cả tháng; căn hộ trống vẫn phát sinh phí.
        </p>
      </header>

      <Form
        className="flex max-w-xl flex-col gap-4"
        onSubmit={(event) => {
          event.preventDefault()
          startPreview()
        }}
      >
        <TextField
          value={monthInput}
          onChange={(value) => {
            setMonthInput(value)
            setMonth(undefined)
          }}
          type="date"
          isInvalid={showErrors && Boolean(monthError)}
        >
          <Label>Tháng thu phí (ngày đầu tháng)</Label>
          <Input />
          <FieldError>{showErrors ? monthError : undefined}</FieldError>
        </TextField>
        <div>
          <Button type="submit" variant="secondary">
            Xem trước kỳ thu
          </Button>
        </div>
      </Form>

      {month && preview.isPending ? <LoadingRows label="Đang tính kỳ thu" /> : null}
      {month && preview.error ? (
        <ErrorBanner
          title="Không tính được kỳ thu"
          error={toApiError(preview.error)}
          onRetry={() => void preview.refetch()}
        />
      ) : null}

      {month && preview.data ? (
        <section className="flex flex-col gap-5" aria-label="Xem trước kỳ thu">
          <div className="flex flex-wrap gap-4">
            {preview.data.rates.map((rate) => (
              <Chip key={rate.feeCode} variant="soft">
                <Chip.Label>
                  {FEE_CODE_LABELS[rate.feeCode]}: {formatVnd(rate.rateVndPerSquareMeter)}/m²
                </Chip.Label>
              </Chip>
            ))}
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            {preview.data.totals.map((total) => (
              <div key={total.feeCode} className="rounded-xl border border-default p-4">
                <p className="text-default-500 text-sm">{FEE_CODE_LABELS[total.feeCode]}</p>
                <p className="text-xl font-semibold">{formatVnd(total.totalAmountDue)}</p>
                <p className="text-default-500 text-sm">{total.chargeCount} khoản phí</p>
              </div>
            ))}
          </div>

          {preview.data.warnings.length > 0 ? (
            <Alert status="danger">
              <Alert.Content>
                <Alert.Title>Không thể chốt kỳ thu</Alert.Title>
                <Alert.Description>
                  <ul className="list-disc pl-5">
                    {preview.data.warnings.map((warning) => (
                      <li key={`${warning.code}-${warning.apartmentId ?? warning.apartmentCode}`}>
                        {WARNING_LABELS[warning.code] ?? warning.code}
                        {warning.apartmentCode ? `: ${warning.apartmentCode}` : ''}
                      </li>
                    ))}
                  </ul>
                  Hãy gán chủ sở hữu cho các căn hộ trên rồi xem trước lại.
                </Alert.Description>
              </Alert.Content>
            </Alert>
          ) : null}

          <Table>
            <Table.ScrollContainer>
              <Table.Content aria-label="Căn hộ trong kỳ thu">
                <Table.Header>
                  <Table.Column isRowHeader>Căn hộ</Table.Column>
                  <Table.Column>Diện tích</Table.Column>
                  <Table.Column>Phí dịch vụ</Table.Column>
                  <Table.Column>Phí quản lý</Table.Column>
                </Table.Header>
                <Table.Body>
                  {preview.data.apartments.slice(0, APARTMENT_PREVIEW_LIMIT).map((apartment) => (
                    <Table.Row key={apartment.apartmentId} id={apartment.apartmentId}>
                      <Table.Cell>{apartment.apartmentCode}</Table.Cell>
                      <Table.Cell>{formatArea(apartment.areaSquareMeters)}</Table.Cell>
                      {(['SERVICE_FEE', 'MANAGEMENT_FEE'] as const).map((code) => (
                        <Table.Cell key={code}>
                          {formatVnd(
                            apartment.charges.find((charge) => charge.feeCode === code)
                              ?.amountDue ?? 0,
                          )}
                        </Table.Cell>
                      ))}
                    </Table.Row>
                  ))}
                </Table.Body>
              </Table.Content>
            </Table.ScrollContainer>
          </Table>
          {preview.data.apartments.length > APARTMENT_PREVIEW_LIMIT ? (
            <p className="text-default-500 text-sm">
              Hiển thị {APARTMENT_PREVIEW_LIMIT}/{preview.data.apartments.length} căn hộ; mọi căn hộ
              đều được tính khi chốt kỳ.
            </p>
          ) : null}

          <Form
            className="flex max-w-xl flex-col gap-4"
            onSubmit={(event) => {
              event.preventDefault()
              submit()
            }}
          >
            <TextField
              value={dueDate}
              onChange={setDueDate}
              type="date"
              isInvalid={showErrors && Boolean(dueError)}
            >
              <Label>Hạn nộp</Label>
              <Input />
              <FieldError>{showErrors ? dueError : undefined}</FieldError>
            </TextField>

            {confirm.error ? (
              <Alert status="danger">
                <Alert.Content>
                  <Alert.Description>{toApiError(confirm.error).message}</Alert.Description>
                </Alert.Content>
              </Alert>
            ) : null}

            <div className="flex gap-2">
              <Button
                type="submit"
                variant="primary"
                isDisabled={confirm.isPending || blockingWarnings.length > 0}
              >
                {confirm.isPending ? 'Đang chốt…' : 'Chốt kỳ thu'}
              </Button>
              <Link to="/billing" className={buttonVariants({ variant: 'ghost' })}>
                Hủy
              </Link>
            </div>
          </Form>
        </section>
      ) : null}
    </div>
  )
}
