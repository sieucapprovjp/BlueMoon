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
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { toApiError } from '@/lib/api/errors'
import { formatVnd } from '@/lib/format/currency'
import { formatDate, formatMonth } from '@/lib/format/date'
import { VEHICLE_TYPE_LABELS } from '@/features/vehicle/format'
import { PARKING_FEE_LABELS, PARKING_WARNING_LABELS } from '../format'
import { useConfirmParkingCharges, useParkingPreview } from '../queries/parkingFeeQueries'
import type { ParkingConfirmation } from '../types/parkingFee'
import { validateConfirmMonth } from '../validation'

const LINE_PREVIEW_LIMIT = 50

/** Two steps: choose the month and review the computed preview, then confirm the batch. */
export function ParkingChargeWizardPage() {
  const [monthInput, setMonthInput] = useState('')
  const [month, setMonth] = useState<string | undefined>()
  const [showErrors, setShowErrors] = useState(false)
  const [confirmation, setConfirmation] = useState<ParkingConfirmation | null>(null)

  const preview = useParkingPreview(month)
  const confirm = useConfirmParkingCharges()
  const monthError = validateConfirmMonth(monthInput)
  const warnings = preview.data?.warnings ?? []
  const previewError = preview.error ? toApiError(preview.error) : null

  function startPreview() {
    setShowErrors(true)
    if (monthError) return
    setMonth(monthInput)
    setShowErrors(false)
  }

  function submit() {
    if (!month || warnings.length > 0) return
    confirm.mutate(month, {
      onSuccess: (result) => {
        setConfirmation(result)
        Toast.toast.success(
          result.created ? 'Đã chốt phí gửi xe.' : 'Tháng này đã được chốt phí gửi xe trước đó.',
        )
      },
    })
  }

  if (confirmation) {
    const { batch, created } = confirmation
    return (
      <div className="flex flex-col gap-6 p-6">
        <header className="flex flex-col gap-1">
          <h1 className="text-2xl font-semibold">
            {created ? 'Đã chốt phí gửi xe' : 'Phí gửi xe của tháng này đã được chốt'}
          </h1>
          <p className="text-default-500">
            Tháng {formatMonth(batch.billingMonth)} · hạn nộp {formatDate(batch.dueDate)} ·{' '}
            {batch.chargeCount} khoản phí · tổng {formatVnd(batch.totalAmountDue)}
          </p>
        </header>
        {!created ? (
          <Alert status="warning">
            <Alert.Content>
              <Alert.Description>
                Hệ thống giữ nguyên các khoản phí đã chốt và không tạo thêm, nên không có khoản nào
                bị tính hai lần. Dùng chức năng tạo lại nếu cần thay một khoản đã hủy.
              </Alert.Description>
            </Alert.Content>
          </Alert>
        ) : null}
        <div className="flex gap-2">
          <Link to="/parking-charges" className={buttonVariants({ variant: 'primary' })}>
            Xem phí gửi xe
          </Link>
          <Link to="/vehicles" className={buttonVariants({ variant: 'secondary' })}>
            Về danh sách phương tiện
          </Link>
        </div>
      </div>
    )
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-col gap-1">
        <h1 className="text-2xl font-semibold">Chốt phí gửi xe</h1>
        <p className="text-default-500">
          Bước {month ? '2/2: xem trước và chốt' : '1/2: chọn tháng'}. Mỗi xe còn đăng ký vào ngày
          đầu tháng bị tính trọn một tháng, không tính theo ngày; hạn nộp lấy theo kỳ thu phí bắt
          buộc của tháng đó, nên phải chốt kỳ đó trước.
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
            Xem trước phí gửi xe
          </Button>
        </div>
      </Form>

      {month && preview.isPending ? <LoadingRows label="Đang tính phí gửi xe" /> : null}
      {month && previewError ? (
        <ErrorBanner
          title="Không tính được phí gửi xe"
          error={previewError}
          onRetry={() => void preview.refetch()}
        />
      ) : null}

      {month && preview.data ? (
        <section className="flex flex-col gap-5" aria-label="Xem trước phí gửi xe">
          <div className="flex flex-wrap gap-4">
            {preview.data.rates.map((rate) => (
              <Chip key={rate.feeCode} variant="soft">
                <Chip.Label>
                  {PARKING_FEE_LABELS[rate.feeCode]}: {formatVnd(rate.rateVndPerVehicle)}/xe
                </Chip.Label>
              </Chip>
            ))}
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            {preview.data.totals.map((total) => (
              <div key={total.feeCode} className="rounded-xl border border-default p-4">
                <p className="text-default-500 text-sm">{PARKING_FEE_LABELS[total.feeCode]}</p>
                <p className="text-xl font-semibold">{formatVnd(total.totalAmount)}</p>
                <p className="text-default-500 text-sm">{total.vehicleCount} xe</p>
              </div>
            ))}
          </div>

          {warnings.length > 0 ? (
            <Alert status="danger">
              <Alert.Content>
                <Alert.Title>Không thể chốt phí gửi xe</Alert.Title>
                <Alert.Description>
                  <ul className="list-disc pl-5">
                    {warnings.map((warning) => (
                      <li key={`${warning.code}-${warning.vehicleRegistrationId}`}>
                        {PARKING_WARNING_LABELS[warning.code] ?? warning.code}: xe{' '}
                        {warning.plateNumber}
                        {warning.apartmentCode ? ` (${warning.apartmentCode})` : ''}
                      </li>
                    ))}
                  </ul>
                  Hãy xử lý các xe trên (gán chủ sở hữu hoặc ngừng đăng ký) rồi xem trước lại.
                </Alert.Description>
              </Alert.Content>
            </Alert>
          ) : null}

          {preview.data.items.length === 0 && warnings.length === 0 ? (
            <p className="text-default-500">Không có xe nào còn đăng ký vào ngày đầu tháng này.</p>
          ) : null}

          {preview.data.items.length > 0 ? (
            <>
              <Table>
                <Table.ScrollContainer>
                  <Table.Content aria-label="Xe trong kỳ thu phí gửi xe">
                    <Table.Header>
                      <Table.Column isRowHeader>Căn hộ</Table.Column>
                      <Table.Column>Biển số</Table.Column>
                      <Table.Column>Loại xe</Table.Column>
                      <Table.Column>Phí</Table.Column>
                    </Table.Header>
                    <Table.Body>
                      {preview.data.items.slice(0, LINE_PREVIEW_LIMIT).map((line) => (
                        <Table.Row key={line.vehicleRegistrationId} id={line.vehicleRegistrationId}>
                          <Table.Cell>{line.apartmentCode}</Table.Cell>
                          <Table.Cell>{line.plateNumber}</Table.Cell>
                          <Table.Cell>{VEHICLE_TYPE_LABELS[line.vehicleType]}</Table.Cell>
                          <Table.Cell>{formatVnd(line.amountDue)}</Table.Cell>
                        </Table.Row>
                      ))}
                    </Table.Body>
                  </Table.Content>
                </Table.ScrollContainer>
              </Table>
              {preview.data.items.length > LINE_PREVIEW_LIMIT ? (
                <p className="text-default-500 text-sm">
                  Hiển thị {LINE_PREVIEW_LIMIT}/{preview.data.items.length} xe; mọi xe đều được tính
                  khi chốt.
                </p>
              ) : null}
            </>
          ) : null}

          {confirm.error ? (
            <Alert status="danger">
              <Alert.Content>
                <Alert.Description>{toApiError(confirm.error).message}</Alert.Description>
              </Alert.Content>
            </Alert>
          ) : null}

          <div className="flex gap-2">
            <Button
              variant="primary"
              isDisabled={confirm.isPending || warnings.length > 0}
              onPress={submit}
            >
              {confirm.isPending ? 'Đang chốt…' : 'Chốt phí gửi xe'}
            </Button>
            <Link to="/parking-charges" className={buttonVariants({ variant: 'ghost' })}>
              Hủy
            </Link>
          </div>
        </section>
      ) : null}
    </div>
  )
}
