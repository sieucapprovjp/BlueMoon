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
import { PARKING_FEE_OPTIONS } from '../format'
import type { ParkingFeeCode, ParkingRateRequest } from '../types/parkingFee'
import {
  EMPTY_PARKING_RATE_FORM,
  toParkingRateRequest,
  validateParkingRate,
  type ParkingRateFormErrors,
  type ParkingRateFormValues,
} from '../validation'

interface ParkingRateFormProps {
  isSubmitting: boolean
  serverError: ApiError | null
  onSubmit: (request: ParkingRateRequest) => void
}

export function ParkingRateForm({ isSubmitting, serverError, onSubmit }: ParkingRateFormProps) {
  const [values, setValues] = useState<ParkingRateFormValues>(EMPTY_PARKING_RATE_FORM)
  const [clientErrors, setClientErrors] = useState<ParkingRateFormErrors>({})

  const serverFieldErrors = serverError?.fieldErrors ?? {}
  const errors: ParkingRateFormErrors = {
    feeCode: clientErrors.feeCode ?? serverFieldErrors.feeCode,
    rate: clientErrors.rate ?? serverFieldErrors.rateVndPerVehicle,
    effectiveFrom: clientErrors.effectiveFrom ?? serverFieldErrors.effectiveFrom,
    effectiveTo: clientErrors.effectiveTo ?? serverFieldErrors.effectiveTo,
  }
  const hasFieldErrors = Object.values(errors).some(Boolean)
  const generalError = serverError && !hasFieldErrors ? serverError.message : null

  function patch(changes: Partial<ParkingRateFormValues>) {
    setValues((current) => ({ ...current, ...changes }))
    setClientErrors((current) => {
      const next = { ...current }
      for (const field of Object.keys(changes) as (keyof ParkingRateFormValues)[]) {
        delete next[field]
      }
      return next
    })
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const nextErrors = validateParkingRate(values)
    setClientErrors(nextErrors)
    if (Object.keys(nextErrors).length > 0) return
    onSubmit(toParkingRateRequest(values))
  }

  return (
    <Form className="flex max-w-xl flex-col gap-5" onSubmit={handleSubmit}>
      <Select
        selectedKey={values.feeCode || null}
        onSelectionChange={(key) =>
          patch({ feeCode: key === null ? '' : (String(key) as ParkingFeeCode) })
        }
        isInvalid={Boolean(errors.feeCode)}
      >
        <Label>Loại xe</Label>
        <Select.Trigger>
          <Select.Value />
          <Select.Indicator />
        </Select.Trigger>
        <Select.Popover>
          <ListBox>
            {PARKING_FEE_OPTIONS.map((option) => (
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
        onChange={(rate) => patch({ rate: Number.isNaN(rate) ? undefined : rate })}
        minValue={0}
        isInvalid={Boolean(errors.rate)}
      >
        <Label>Đơn giá (VND/xe/tháng)</Label>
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
          {isSubmitting ? 'Đang lưu…' : 'Thêm mức phí'}
        </Button>
        <Link to="/parking-rates" className={buttonVariants({ variant: 'ghost' })}>
          Hủy
        </Link>
      </div>
    </Form>
  )
}
