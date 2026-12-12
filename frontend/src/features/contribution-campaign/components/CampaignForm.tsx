import {
  Alert,
  Button,
  FieldError,
  Form,
  Input,
  Label,
  NumberField,
  TextField,
  TextArea,
  buttonVariants,
} from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import type { ApiError } from '@/lib/api/errors'
import type { CampaignRequest } from '../types/campaign'
import {
  toCampaignRequest,
  validateCampaign,
  type CampaignFormErrors,
  type CampaignFormValues,
} from '../validation'

interface CampaignFormProps {
  initialValues: CampaignFormValues
  submitLabel: string
  isSubmitting: boolean
  serverError: ApiError | null
  onSubmit: (request: CampaignRequest) => void
}

function toOptionalNumber(value: number): number | undefined {
  return Number.isNaN(value) ? undefined : value
}

export function CampaignForm({
  initialValues,
  submitLabel,
  isSubmitting,
  serverError,
  onSubmit,
}: CampaignFormProps) {
  const [values, setValues] = useState<CampaignFormValues>(initialValues)
  const [clientErrors, setClientErrors] = useState<CampaignFormErrors>({})

  const serverFieldErrors = serverError?.fieldErrors ?? {}
  const errors: CampaignFormErrors = {
    name: clientErrors.name ?? serverFieldErrors.name,
    startDate: clientErrors.startDate ?? serverFieldErrors.startDate,
    endDate: clientErrors.endDate ?? serverFieldErrors.endDate,
    targetAmount: clientErrors.targetAmount ?? serverFieldErrors.targetAmount,
    suggestedAmount: clientErrors.suggestedAmount ?? serverFieldErrors.suggestedAmount,
  }
  const hasFieldErrors = Object.values(errors).some(Boolean)
  const generalError = serverError && !hasFieldErrors ? serverError.message : null

  function patch(changes: Partial<CampaignFormValues>) {
    setValues((current) => ({ ...current, ...changes }))
    setClientErrors((current) => {
      const next = { ...current }
      for (const field of Object.keys(changes) as (keyof CampaignFormValues)[]) {
        delete next[field]
      }
      return next
    })
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const nextErrors = validateCampaign(values)
    setClientErrors(nextErrors)
    if (Object.keys(nextErrors).length > 0) return
    onSubmit(toCampaignRequest(values))
  }

  return (
    <Form className="flex max-w-2xl flex-col gap-5" onSubmit={handleSubmit}>
      <TextField
        value={values.name}
        onChange={(name) => patch({ name })}
        isInvalid={Boolean(errors.name)}
      >
        <Label>Tên đợt ủng hộ</Label>
        <Input placeholder="Ví dụ: Quỹ vì người nghèo" autoComplete="off" />
        <FieldError>{errors.name}</FieldError>
      </TextField>

      <TextField value={values.description} onChange={(description) => patch({ description })}>
        <Label>Mô tả (không bắt buộc)</Label>
        <TextArea rows={3} />
      </TextField>

      <div className="grid gap-4 sm:grid-cols-2">
        <TextField
          value={values.startDate}
          onChange={(startDate) => patch({ startDate })}
          type="date"
          isInvalid={Boolean(errors.startDate)}
        >
          <Label>Bắt đầu</Label>
          <Input />
          <FieldError>{errors.startDate}</FieldError>
        </TextField>

        <TextField
          value={values.endDate}
          onChange={(endDate) => patch({ endDate })}
          type="date"
          isInvalid={Boolean(errors.endDate)}
        >
          <Label>Kết thúc</Label>
          <Input />
          <FieldError>{errors.endDate}</FieldError>
        </TextField>
      </div>

      <div className="grid gap-4 sm:grid-cols-2">
        <NumberField
          value={values.targetAmount}
          onChange={(target) => patch({ targetAmount: toOptionalNumber(target) })}
          minValue={1}
          isInvalid={Boolean(errors.targetAmount)}
        >
          <Label>Mục tiêu (VND, không bắt buộc)</Label>
          <NumberField.Group>
            <NumberField.Input />
          </NumberField.Group>
          <FieldError>{errors.targetAmount}</FieldError>
        </NumberField>

        <NumberField
          value={values.suggestedAmount}
          onChange={(suggested) => patch({ suggestedAmount: toOptionalNumber(suggested) })}
          minValue={1}
          isInvalid={Boolean(errors.suggestedAmount)}
        >
          <Label>Mức gợi ý (VND, không bắt buộc)</Label>
          <NumberField.Group>
            <NumberField.Input />
          </NumberField.Group>
          <FieldError>{errors.suggestedAmount}</FieldError>
        </NumberField>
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
          {isSubmitting ? 'Đang lưu…' : submitLabel}
        </Button>
        <Link to="/contribution-campaigns" className={buttonVariants({ variant: 'ghost' })}>
          Hủy
        </Link>
      </div>
    </Form>
  )
}
