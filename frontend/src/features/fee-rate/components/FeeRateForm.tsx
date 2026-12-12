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
import type { ApiError } from '@/lib/api/errors'
import { FEE_CODE_OPTIONS } from '../format'
import type { FeeCode, FeeRateRequest } from '../types/feeRate'
import {
  toFeeRateRequest,
  validateFeeRate,
  type FeeRateFormErrors,
  type FeeRateFormValues,
} from '../validation'

interface FeeRateFormProps {
  initialValues: FeeRateFormValues
  submitLabel: string
  isSubmitting: boolean
  serverError: ApiError | null
  onSubmit: (request: FeeRateRequest) => void
}

function toOptionalNumber(value: number): number | undefined {
  return Number.isNaN(value) ? undefined : value
}

export function FeeRateForm({
  initialValues,
  submitLabel,
  isSubmitting,
  serverError,
  onSubmit,
}: FeeRateFormProps) {
  const [values, setValues] = useState<FeeRateFormValues>(initialValues)
  const [clientErrors, setClientErrors] = useState<FeeRateFormErrors>({})

  const serverFieldErrors = serverError?.fieldErrors ?? {}
  const errors: FeeRateFormErrors = {
    feeCode: clientErrors.feeCode ?? serverFieldErrors.feeCode,
    rate: clientErrors.rate ?? serverFieldErrors.rateVndPerSquareMeter,
    effectiveFrom: clientErrors.effectiveFrom ?? serverFieldErrors.effectiveFrom,
    effectiveTo: clientErrors.effectiveTo ?? serverFieldErrors.effectiveTo,
  }
  const hasFieldErrors = Object.values(errors).some(Boolean)
  const generalError = serverError && !hasFieldErrors ? serverError.message : null

  function patch(changes: Partial<FeeRateFormValues>) {
    setValues((current) => ({ ...current, ...changes }))
    setClientErrors((current) => {
      const next = { ...current }
      for (const field of Object.keys(changes) as (keyof FeeRateFormValues)[]) {
        delete next[field]
      }
      return next
    })
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const nextErrors = validateFeeRate(values)
    setClientErrors(nextErrors)
    if (Object.keys(nextErrors).length > 0) return
    onSubmit(toFeeRateRequest(values))
  }

  return (
    <Form className="flex max-w-xl flex-col gap-5" onSubmit={handleSubmit}>
      <Select
        selectedKey={values.feeCode || null}
        onSelectionChange={(key) =>
          patch({ feeCode: key === null ? '' : (String(key) as FeeCode) })
        }
        isInvalid={Boolean(errors.feeCode)}
      >
        <Label>Loại phí</Label>
        <Select.Trigger>
          <Select.Value />
          <Select.Indicator />
        </Select.Trigger>
        <Select.Popover>
          <ListBox>
            {FEE_CODE_OPTIONS.map((option) => (
              <ListBox.Item key={option.id} id={option.id} textValue={option.label}>
                {option.label}
              </ListBox.Item>
            ))}
          </ListBox>
        </Select.Popover>
        <FieldError>{errors.feeCode}</FieldError>
      </Select>

      <NumberField
        value={values.rate}
        onChange={(rate) => patch({ rate: toOptionalNumber(rate) })}
        minValue={2500}
        isInvalid={Boolean(errors.rate)}
      >
        <Label>Đơn giá (VND/m²/tháng)</Label>
        <NumberField.Group>
          <NumberField.Input />
        </NumberField.Group>
        <FieldError>{errors.rate}</FieldError>
      </NumberField>

      <TextField
        value={values.effectiveFrom}
        onChange={(effectiveFrom) => patch({ effectiveFrom })}
        type="date"
        isInvalid={Boolean(errors.effectiveFrom)}
      >
        <Label>Bắt đầu từ tháng</Label>
        <Input />
        <FieldError>{errors.effectiveFrom}</FieldError>
      </TextField>

      <TextField
        value={values.effectiveTo}
        onChange={(effectiveTo) => patch({ effectiveTo })}
        type="date"
        isInvalid={Boolean(errors.effectiveTo)}
      >
        <Label>Kết thúc từ tháng (không bắt buộc)</Label>
        <Input />
        <FieldError>{errors.effectiveTo}</FieldError>
      </TextField>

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
        <Link to="/fee-rates" className={buttonVariants({ variant: 'ghost' })}>
          Hủy
        </Link>
      </div>
    </Form>
  )
}
