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
  TextField,
  buttonVariants,
} from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { STATUS_LABELS } from '@/features/contribution-campaign/format'
import { useCampaignList } from '@/features/contribution-campaign/queries/campaignQueries'
import { formatDate } from '@/features/fee-rate/format'
import { METHOD_OPTIONS } from '@/features/payment-receipt/format'
import type { PaymentMethod } from '@/features/payment-receipt/types/paymentReceipt'
import { HouseholdPicker } from '@/features/temporary-record/components/HouseholdPicker'
import { PersonPicker } from '@/features/temporary-record/components/PersonPicker'
import type { ApiError } from '@/lib/api/errors'
import type { ContributionReceiptRequest } from '../types/contributionReceipt'
import {
  EMPTY_CONTRIBUTION_FORM,
  toContributionRequest,
  validateContribution,
  type ContributionFormErrors,
  type ContributionFormValues,
} from '../validation'

interface ContributionReceiptFormProps {
  isSubmitting: boolean
  serverError: ApiError | null
  onSubmit: (request: ContributionReceiptRequest) => void
}

export function ContributionReceiptForm({
  isSubmitting,
  serverError,
  onSubmit,
}: ContributionReceiptFormProps) {
  const [values, setValues] = useState<ContributionFormValues>(EMPTY_CONTRIBUTION_FORM)
  const [clientErrors, setClientErrors] = useState<ContributionFormErrors>({})
  const campaigns = useCampaignList({
    page: 0,
    size: 100,
    sort: 'startDate,desc',
    status: 'ACTIVE',
  })

  const serverFieldErrors = serverError?.fieldErrors ?? {}
  const errors: ContributionFormErrors = {
    campaignId: clientErrors.campaignId ?? serverFieldErrors.campaignId,
    householdId: clientErrors.householdId ?? serverFieldErrors.householdId,
    amount: clientErrors.amount ?? serverFieldErrors.amount,
    payerName: clientErrors.payerName ?? serverFieldErrors.payerName,
    paymentReference: clientErrors.paymentReference ?? serverFieldErrors.paymentReference,
  }
  const hasFieldErrors = Object.values(errors).some(Boolean) || 'paidAt' in serverFieldErrors
  const generalError = serverError && !hasFieldErrors ? serverError.message : null
  const paidAtError = serverFieldErrors.paidAt

  function patch(changes: Partial<ContributionFormValues>) {
    setValues((current) => ({ ...current, ...changes }))
    setClientErrors((current) => {
      const next = { ...current }
      for (const field of Object.keys(changes)) {
        delete next[field as keyof ContributionFormErrors]
      }
      return next
    })
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const next = validateContribution(values)
    setClientErrors(next)
    if (Object.keys(next).length > 0) return
    onSubmit(toContributionRequest(values))
  }

  const activeCampaigns = campaigns.data?.items ?? []

  return (
    <Form className="flex max-w-2xl flex-col gap-5" onSubmit={handleSubmit}>
      <Select
        selectedKey={values.campaignId || null}
        onSelectionChange={(key) => patch({ campaignId: key === null ? '' : String(key) })}
        isInvalid={Boolean(errors.campaignId)}
        placeholder={campaigns.isPending ? 'Đang tải…' : 'Chọn đợt ủng hộ'}
      >
        <Label>Đợt ủng hộ đang diễn ra</Label>
        <Select.Trigger>
          <Select.Value />
          <Select.Indicator />
        </Select.Trigger>
        <Select.Popover>
          <ListBox>
            {activeCampaigns.map((campaign) => (
              <ListBox.Item
                key={campaign.id}
                id={campaign.id}
                textValue={`${campaign.name} (${STATUS_LABELS[campaign.status]})`}
              >
                {campaign.name} · {formatDate(campaign.startDate)}–{formatDate(campaign.endDate)}
              </ListBox.Item>
            ))}
          </ListBox>
        </Select.Popover>
        <FieldError>{errors.campaignId}</FieldError>
      </Select>

      <HouseholdPicker
        label="Hộ gia đình đóng góp"
        value={values.householdId}
        onChange={(householdId) => patch({ householdId })}
        activeOnly
        error={errors.householdId}
      />

      <NumberField
        value={values.amount}
        onChange={(amount) => patch({ amount: Number.isNaN(amount) ? undefined : amount })}
        minValue={0}
        isInvalid={Boolean(errors.amount)}
      >
        <Label>Số tiền đóng góp (VND)</Label>
        <NumberField.Group>
          <NumberField.Input />
        </NumberField.Group>
        <FieldError>{errors.amount}</FieldError>
      </NumberField>

      <div className="grid gap-4 sm:grid-cols-2">
        <TextField
          value={values.payerName}
          onChange={(payerName) => patch({ payerName })}
          isInvalid={Boolean(errors.payerName)}
          isRequired
        >
          <Label>Người nộp tiền</Label>
          <Input />
          <FieldError>{errors.payerName}</FieldError>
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
          isInvalid={Boolean(errors.paymentReference)}
        >
          <Label>Mã tham chiếu (không bắt buộc)</Label>
          <Input />
          <FieldError>{errors.paymentReference}</FieldError>
        </TextField>

        <TextField value={values.note} onChange={(note) => patch({ note })}>
          <Label>Ghi chú (không bắt buộc)</Label>
          <Input />
        </TextField>
      </div>

      <PersonPicker
        label="Liên kết cư dân (không bắt buộc)"
        value={values.payerPersonId}
        onChange={(payerPersonId) => patch({ payerPersonId })}
        emptyLabel="Không liên kết"
        activeOnly
      />

      {paidAtError ? <p className="text-sm text-danger">{paidAtError}</p> : null}
      {generalError ? (
        <Alert status="danger">
          <Alert.Content>
            <Alert.Description>{generalError}</Alert.Description>
          </Alert.Content>
        </Alert>
      ) : null}

      <div className="flex flex-wrap gap-2">
        <Button type="submit" variant="primary" isDisabled={isSubmitting}>
          {isSubmitting ? 'Đang lưu…' : 'Ghi nhận đóng góp'}
        </Button>
        <Link to="/contribution-receipts" className={buttonVariants({ variant: 'ghost' })}>
          Hủy
        </Link>
      </div>
    </Form>
  )
}
