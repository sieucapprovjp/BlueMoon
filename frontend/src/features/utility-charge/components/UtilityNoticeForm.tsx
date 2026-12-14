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
import { ApartmentPicker } from '@/components/pickers/ApartmentPicker'
import type { ApiError } from '@/lib/api/errors'
import { UTILITY_TYPE_OPTIONS, isMetered } from '../format'
import type { UtilityNoticeRequest, UtilityType } from '../types/utilityCharge'
import {
  EMPTY_NOTICE_FORM,
  toNoticeRequest,
  validateNotice,
  type UtilityNoticeFormErrors,
  type UtilityNoticeFormValues,
} from '../validation'

interface UtilityNoticeFormProps {
  initial?: Partial<UtilityNoticeFormValues>
  /** Set when the form replaces a voided notice. */
  replacesNoticeId?: string
  isSubmitting: boolean
  serverError: ApiError | null
  onSubmit: (request: UtilityNoticeRequest) => void
}

export function UtilityNoticeForm({
  initial,
  replacesNoticeId,
  isSubmitting,
  serverError,
  onSubmit,
}: UtilityNoticeFormProps) {
  const [values, setValues] = useState<UtilityNoticeFormValues>({
    ...EMPTY_NOTICE_FORM,
    ...initial,
  })
  const [clientErrors, setClientErrors] = useState<UtilityNoticeFormErrors>({})

  const serverFieldErrors = serverError?.fieldErrors ?? {}
  const errors: UtilityNoticeFormErrors = {
    apartmentId: clientErrors.apartmentId ?? serverFieldErrors.apartmentId,
    utilityType: clientErrors.utilityType ?? serverFieldErrors.utilityType,
    serviceMonth: clientErrors.serviceMonth ?? serverFieldErrors.serviceMonth,
    provider: clientErrors.provider ?? serverFieldErrors.provider,
    providerReference: clientErrors.providerReference ?? serverFieldErrors.providerReference,
    amount: clientErrors.amount ?? serverFieldErrors.amountVnd,
    dueDate: clientErrors.dueDate ?? serverFieldErrors.dueDate,
    readingFrom: clientErrors.readingFrom ?? serverFieldErrors.readingFrom,
    readingTo: clientErrors.readingTo ?? serverFieldErrors.readingTo,
  }
  const hasFieldErrors = Object.values(errors).some(Boolean)
  const generalError = serverError && !hasFieldErrors ? serverError.message : null
  const metered = isMetered(values.utilityType)

  function patch(changes: Partial<UtilityNoticeFormValues>) {
    setValues((current) => ({ ...current, ...changes }))
    setClientErrors((current) => {
      const next = { ...current }
      for (const field of Object.keys(changes) as (keyof UtilityNoticeFormValues)[]) {
        delete next[field]
      }
      return next
    })
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const nextErrors = validateNotice(values)
    setClientErrors(nextErrors)
    if (Object.keys(nextErrors).length > 0) return
    onSubmit(toNoticeRequest(values, replacesNoticeId))
  }

  return (
    <Form className="flex max-w-xl flex-col gap-5" onSubmit={handleSubmit}>
      <ApartmentPicker
        value={values.apartmentId}
        onChange={(apartmentId) => patch({ apartmentId })}
        error={errors.apartmentId}
      />

      <Select
        selectedKey={values.utilityType || null}
        onSelectionChange={(key) => {
          const utilityType = key === null ? '' : (String(key) as UtilityType)
          // Internet has no meter, so stale readings must not be sent.
          patch(
            isMetered(utilityType)
              ? { utilityType }
              : { utilityType, readingFrom: undefined, readingTo: undefined },
          )
        }}
        isInvalid={Boolean(errors.utilityType)}
      >
        <Label>Loại tiện ích</Label>
        <Select.Trigger>
          <Select.Value />
          <Select.Indicator />
        </Select.Trigger>
        <Select.Popover>
          <ListBox>
            {UTILITY_TYPE_OPTIONS.map((option) => (
              <ListBox.Item key={option.id} id={option.id} textValue={option.label}>
                {option.label}
              </ListBox.Item>
            ))}
          </ListBox>
        </Select.Popover>
        <FieldError>{errors.utilityType}</FieldError>
      </Select>

      <TextField
        value={values.serviceMonth}
        onChange={(serviceMonth) => patch({ serviceMonth })}
        type="date"
        isInvalid={Boolean(errors.serviceMonth)}
      >
        <Label>Tháng sử dụng dịch vụ (ngày đầu tháng)</Label>
        <Input />
        <FieldError>{errors.serviceMonth}</FieldError>
      </TextField>

      <TextField
        value={values.provider}
        onChange={(provider) => patch({ provider })}
        isInvalid={Boolean(errors.provider)}
      >
        <Label>Nhà cung cấp</Label>
        <Input />
        <FieldError>{errors.provider}</FieldError>
      </TextField>

      <TextField
        value={values.providerReference}
        onChange={(providerReference) => patch({ providerReference })}
        isInvalid={Boolean(errors.providerReference)}
      >
        <Label>Mã tham chiếu trên thông báo (không bắt buộc)</Label>
        <Input />
        <FieldError>{errors.providerReference}</FieldError>
      </TextField>

      <NumberField
        value={values.amount}
        onChange={(amount) => patch({ amount: Number.isNaN(amount) ? undefined : amount })}
        minValue={0}
        isInvalid={Boolean(errors.amount)}
      >
        <Label>Số tiền theo thông báo (VND)</Label>
        <NumberField.Group>
          <NumberField.Input />
        </NumberField.Group>
        <FieldError>{errors.amount}</FieldError>
      </NumberField>

      <TextField
        value={values.dueDate}
        onChange={(dueDate) => patch({ dueDate })}
        type="date"
        isInvalid={Boolean(errors.dueDate)}
      >
        <Label>Hạn nộp</Label>
        <Input />
        <FieldError>{errors.dueDate}</FieldError>
      </TextField>

      {metered ? (
        <div className="grid gap-4 sm:grid-cols-2">
          <NumberField
            value={values.readingFrom}
            onChange={(readingFrom) =>
              patch({ readingFrom: Number.isNaN(readingFrom) ? undefined : readingFrom })
            }
            minValue={0}
            isInvalid={Boolean(errors.readingFrom)}
          >
            <Label>Chỉ số đầu (không bắt buộc)</Label>
            <NumberField.Group>
              <NumberField.Input />
            </NumberField.Group>
            <FieldError>{errors.readingFrom}</FieldError>
          </NumberField>
          <NumberField
            value={values.readingTo}
            onChange={(readingTo) =>
              patch({ readingTo: Number.isNaN(readingTo) ? undefined : readingTo })
            }
            minValue={0}
            isInvalid={Boolean(errors.readingTo)}
          >
            <Label>Chỉ số cuối (không bắt buộc)</Label>
            <NumberField.Group>
              <NumberField.Input />
            </NumberField.Group>
            <FieldError>{errors.readingTo}</FieldError>
          </NumberField>
        </div>
      ) : null}

      {generalError ? (
        <Alert status="danger">
          <Alert.Content>
            <Alert.Description>{generalError}</Alert.Description>
          </Alert.Content>
        </Alert>
      ) : null}

      <div className="flex flex-wrap gap-2">
        <Button type="submit" variant="primary" isDisabled={isSubmitting}>
          {isSubmitting
            ? 'Đang lưu…'
            : replacesNoticeId
              ? 'Ghi thông báo thay thế'
              : 'Ghi thông báo'}
        </Button>
        <Link to="/utility-notices" className={buttonVariants({ variant: 'ghost' })}>
          Hủy
        </Link>
      </div>
    </Form>
  )
}
