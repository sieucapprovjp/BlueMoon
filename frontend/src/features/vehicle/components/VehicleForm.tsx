import {
  Alert,
  Button,
  FieldError,
  Form,
  Input,
  Label,
  ListBox,
  Select,
  TextField,
  buttonVariants,
} from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { HouseholdPicker } from '@/components/pickers/HouseholdPicker'
import type { ApiError } from '@/lib/api/errors'
import { VEHICLE_TYPE_OPTIONS } from '../format'
import type { VehicleRegisterRequest, VehicleType } from '../types/vehicle'
import {
  EMPTY_VEHICLE_FORM,
  normalizePlate,
  toRegisterRequest,
  validateVehicleForm,
  type VehicleFormErrors,
  type VehicleFormValues,
} from '../validation'

interface VehicleFormProps {
  /** Business date (YYYY-MM-DD); a registration cannot start after it. */
  today: string
  isSubmitting: boolean
  serverError: ApiError | null
  onSubmit: (request: VehicleRegisterRequest) => void
}

export function VehicleForm({ today, isSubmitting, serverError, onSubmit }: VehicleFormProps) {
  const [values, setValues] = useState<VehicleFormValues>(EMPTY_VEHICLE_FORM)
  const [clientErrors, setClientErrors] = useState<VehicleFormErrors>({})

  const serverFieldErrors = serverError?.fieldErrors ?? {}
  const errors: VehicleFormErrors = {
    plateNumber: clientErrors.plateNumber ?? serverFieldErrors.plateNumber,
    vehicleType: clientErrors.vehicleType ?? serverFieldErrors.vehicleType,
    householdId: clientErrors.householdId ?? serverFieldErrors.householdId,
    startDate: clientErrors.startDate ?? serverFieldErrors.startDate,
    description: clientErrors.description ?? serverFieldErrors.description,
  }
  const hasFieldErrors = Object.values(errors).some(Boolean)
  const generalError = serverError && !hasFieldErrors ? serverError.message : null
  const normalized = normalizePlate(values.plateNumber)

  function patch(changes: Partial<VehicleFormValues>) {
    setValues((current) => ({ ...current, ...changes }))
    setClientErrors((current) => {
      const next = { ...current }
      for (const field of Object.keys(changes) as (keyof VehicleFormValues)[]) delete next[field]
      return next
    })
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const nextErrors = validateVehicleForm(values, today)
    setClientErrors(nextErrors)
    if (Object.keys(nextErrors).length > 0) return
    onSubmit(toRegisterRequest(values))
  }

  return (
    <Form className="flex max-w-xl flex-col gap-5" onSubmit={handleSubmit}>
      <TextField
        value={values.plateNumber}
        onChange={(plateNumber) => patch({ plateNumber })}
        isInvalid={Boolean(errors.plateNumber)}
      >
        <Label>Biển số xe</Label>
        <Input placeholder="Ví dụ: 59A1-123.45" />
        <FieldError>{errors.plateNumber}</FieldError>
      </TextField>
      {normalized && !errors.plateNumber ? (
        <p className="text-default-500 -mt-3 text-sm">Biển số lưu trữ: {normalized}</p>
      ) : null}

      <Select
        selectedKey={values.vehicleType || null}
        onSelectionChange={(key) =>
          patch({ vehicleType: key === null ? '' : (String(key) as VehicleType) })
        }
        isInvalid={Boolean(errors.vehicleType)}
      >
        <Label>Loại xe</Label>
        <Select.Trigger>
          <Select.Value />
          <Select.Indicator />
        </Select.Trigger>
        <Select.Popover>
          <ListBox>
            {VEHICLE_TYPE_OPTIONS.map((option) => (
              <ListBox.Item key={option.id} id={option.id} textValue={option.label}>
                {option.label}
              </ListBox.Item>
            ))}
          </ListBox>
        </Select.Popover>
        <FieldError>{errors.vehicleType}</FieldError>
      </Select>

      <HouseholdPicker
        label="Hộ gia đình đăng ký"
        value={values.householdId}
        onChange={(householdId) => patch({ householdId })}
        activeOnly
        error={errors.householdId}
      />

      <TextField
        value={values.startDate}
        onChange={(startDate) => patch({ startDate })}
        type="date"
        isInvalid={Boolean(errors.startDate)}
      >
        <Label>Ngày bắt đầu đăng ký</Label>
        <Input />
        <FieldError>{errors.startDate}</FieldError>
      </TextField>

      <TextField
        value={values.description}
        onChange={(description) => patch({ description })}
        isInvalid={Boolean(errors.description)}
      >
        <Label>Mô tả (không bắt buộc)</Label>
        <Input />
        <FieldError>{errors.description}</FieldError>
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
          {isSubmitting ? 'Đang lưu…' : 'Đăng ký xe'}
        </Button>
        <Link to="/vehicles" className={buttonVariants({ variant: 'ghost' })}>
          Hủy
        </Link>
      </div>
    </Form>
  )
}
