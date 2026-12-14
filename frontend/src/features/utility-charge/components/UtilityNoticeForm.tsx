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
  TextArea,
  TextField,
  buttonVariants,
} from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { ApartmentPicker } from '@/components/pickers/ApartmentPicker'
import type { ApiError } from '@/lib/api/errors'
import { UTILITY_TYPE_OPTIONS, isMetered } from '../format'
import { UTILITY_TYPE_LABELS } from '../format'
import { formatMonth } from '@/lib/format/date'
import type { UtilityNotice, UtilityNoticeRequest, UtilityType } from '../types/utilityCharge'
import {
  EMPTY_NOTICE_FORM,
  toNoticeRequest,
  validateNotice,
  validateReason,
  type UtilityNoticeFormErrors,
  type UtilityNoticeFormValues,
} from '../validation'

interface UtilityNoticeFormProps {
  initial?: Partial<UtilityNoticeFormValues>
  /** Set when the form corrects an existing notice: the business key is kept and a reason is due. */
  replaces?: UtilityNotice
  isSubmitting: boolean
  serverError: ApiError | null
  onSubmit: (request: UtilityNoticeRequest, reason?: string) => void
}

export function UtilityNoticeForm({
  initial,
  replaces,
  isSubmitting,
  serverError,
  onSubmit,
}: UtilityNoticeFormProps) {
  const [values, setValues] = useState<UtilityNoticeFormValues>({
    ...EMPTY_NOTICE_FORM,
    ...initial,
  })
  const [clientErrors, setClientErrors] = useState<UtilityNoticeFormErrors>({})
  const [reason, setReason] = useState('')
  const [reasonError, setReasonError] = useState<string | undefined>()

  const serverFieldErrors = serverError?.fieldErrors ?? {}
  const errors: UtilityNoticeFormErrors = {
    apartmentId: clientErrors.apartmentId ?? serverFieldErrors.apartmentId,
    utilityType: clientErrors.utilityType ?? serverFieldErrors.utilityType,
    serviceMonth: clientErrors.serviceMonth ?? serverFieldErrors.serviceMonth,
    provider: clientErrors.provider ?? serverFieldErrors.provider,
    providerReference: clientErrors.providerReference ?? serverFieldErrors.providerReference,
    amount: clientErrors.amount ?? serverFieldErrors.amount,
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
    const nextReasonError = replaces ? validateReason(reason) : undefined
    setReasonError(nextReasonError)
    if (Object.keys(nextErrors).length > 0 || nextReasonError) return
    onSubmit(toNoticeRequest(values), replaces ? reason.trim() : undefined)
  }

  return (
    <Form className="flex max-w-xl flex-col gap-5" onSubmit={handleSubmit}>
      {replaces ? (
        <div className="rounded-xl border border-default p-4 text-sm">
          <p className="font-medium">
            {UTILITY_TYPE_LABELS[replaces.utilityType]} · căn hộ {replaces.apartmentCode} · tháng{' '}
            {formatMonth(replaces.serviceMonth)} · {replaces.provider}
          </p>
          <p className="text-default-500">
            Căn hộ, loại, tháng và nhà cung cấp được giữ nguyên khi thay thế thông báo.
          </p>
        </div>
      ) : (
        <>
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
        </>
      )}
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
            <Label>Chỉ số đầu</Label>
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
            <Label>Chỉ số cuối</Label>
            <NumberField.Group>
              <NumberField.Input />
            </NumberField.Group>
            <FieldError>{errors.readingTo}</FieldError>
          </NumberField>
        </div>
      ) : null}

      {replaces ? (
        <TextField
          value={reason}
          onChange={(next) => {
            setReason(next)
            setReasonError(undefined)
          }}
          isInvalid={Boolean(reasonError)}
        >
          <Label>Lý do điều chỉnh</Label>
          <TextArea />
          <FieldError>{reasonError}</FieldError>
        </TextField>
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
          {isSubmitting ? 'Đang lưu…' : replaces ? 'Ghi thông báo thay thế' : 'Ghi thông báo'}
        </Button>
        <Link to="/utility-notices" className={buttonVariants({ variant: 'ghost' })}>
          Hủy
        </Link>
      </div>
    </Form>
  )
}
