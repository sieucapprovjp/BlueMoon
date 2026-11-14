import {
  Alert,
  Button,
  Description,
  FieldError,
  Form,
  Input,
  Label,
  NumberField,
  TextField,
  buttonVariants,
} from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import type { ApiError } from '@/lib/api/errors'
import type { ApartmentRequest } from '../types/apartment'
import {
  toApartmentRequest,
  validateApartment,
  type ApartmentFormErrors,
  type ApartmentFormValues,
} from '../validation'

interface ApartmentFormProps {
  initialValues: ApartmentFormValues
  submitLabel: string
  isSubmitting: boolean
  serverError: ApiError | null
  onSubmit: (request: ApartmentRequest) => void
}

function toOptionalNumber(value: number): number | undefined {
  return Number.isNaN(value) ? undefined : value
}

export function ApartmentForm({
  initialValues,
  submitLabel,
  isSubmitting,
  serverError,
  onSubmit,
}: ApartmentFormProps) {
  const [values, setValues] = useState<ApartmentFormValues>(initialValues)
  const [clientErrors, setClientErrors] = useState<ApartmentFormErrors>({})

  const serverFieldErrors = serverError?.fieldErrors ?? {}
  // A 409 on this resource is always the unique apartment code (ADR-007 keeps
  // ownership out of slice 1), so it maps onto the code field.
  const serverCodeError =
    serverError?.code === 'DATA_CONFLICT' ? 'Mã căn hộ đã tồn tại.' : serverFieldErrors.code

  const errors: ApartmentFormErrors = {
    code: clientErrors.code ?? serverCodeError,
    floor: clientErrors.floor ?? serverFieldErrors.floor,
    areaSquareMeters: clientErrors.areaSquareMeters ?? serverFieldErrors.areaSquareMeters,
  }
  // Field errors are shown next to their inputs; anything else becomes a
  // form-level alert instead of duplicating the message in both places.
  const hasFieldErrors = Boolean(errors.code || errors.floor || errors.areaSquareMeters)
  const generalError = serverError && !hasFieldErrors ? serverError.message : null

  function patch(changes: Partial<ApartmentFormValues>) {
    setValues((current) => ({ ...current, ...changes }))
    setClientErrors((current) => {
      const next = { ...current }
      for (const field of Object.keys(changes) as (keyof ApartmentFormValues)[]) {
        delete next[field]
      }
      return next
    })
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const nextErrors = validateApartment(values)
    setClientErrors(nextErrors)
    if (Object.keys(nextErrors).length > 0) return
    onSubmit(toApartmentRequest(values))
  }

  return (
    <Form className="flex max-w-xl flex-col gap-5" onSubmit={handleSubmit}>
      <TextField
        value={values.code}
        onChange={(code) => patch({ code })}
        isInvalid={Boolean(errors.code)}
      >
        <Label>Mã căn hộ</Label>
        <Input placeholder="Ví dụ: A101" autoComplete="off" />
        <Description>Mã được lưu ở dạng chữ in hoa.</Description>
        <FieldError>{errors.code}</FieldError>
      </TextField>

      <NumberField
        value={values.floor}
        onChange={(floor) => patch({ floor: toOptionalNumber(floor) })}
        minValue={1}
        maxValue={30}
        isInvalid={Boolean(errors.floor)}
      >
        <Label>Tầng</Label>
        <NumberField.Group>
          <NumberField.Input />
        </NumberField.Group>
        <FieldError>{errors.floor}</FieldError>
      </NumberField>

      <NumberField
        value={values.areaSquareMeters}
        onChange={(area) => patch({ areaSquareMeters: toOptionalNumber(area) })}
        minValue={0.01}
        isInvalid={Boolean(errors.areaSquareMeters)}
      >
        <Label>Diện tích (m²)</Label>
        <NumberField.Group>
          <NumberField.Input />
        </NumberField.Group>
        <FieldError>{errors.areaSquareMeters}</FieldError>
      </NumberField>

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
        <Link to="/apartments" className={buttonVariants({ variant: 'ghost' })}>
          Hủy
        </Link>
      </div>
    </Form>
  )
}
