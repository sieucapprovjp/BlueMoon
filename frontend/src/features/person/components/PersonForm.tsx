import {
  Alert,
  Button,
  Description,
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
import type { ApiError } from '@/lib/api/errors'
import type { PersonRequest } from '../types/person'
import {
  toPersonRequest,
  validatePerson,
  type PersonFormErrors,
  type PersonFormValues,
} from '../validation'

interface PersonFormProps {
  initialValues: PersonFormValues
  submitLabel: string
  isSubmitting: boolean
  serverError: ApiError | null
  onSubmit: (request: PersonRequest) => void
}

const GENDER_OPTIONS = [
  { id: '', label: 'Không xác định' },
  { id: 'MALE', label: 'Nam' },
  { id: 'FEMALE', label: 'Nữ' },
  { id: 'OTHER', label: 'Khác' },
]

export function PersonForm({
  initialValues,
  submitLabel,
  isSubmitting,
  serverError,
  onSubmit,
}: PersonFormProps) {
  const [values, setValues] = useState<PersonFormValues>(initialValues)
  const [clientErrors, setClientErrors] = useState<PersonFormErrors>({})

  const serverFieldErrors = serverError?.fieldErrors ?? {}
  // A 409 on this resource is always the unique national ID; map onto nationalId field.
  const serverNationalIdError =
    serverError?.code === 'DATA_CONFLICT' ? 'Số CCCD đã tồn tại.' : serverFieldErrors.nationalId

  const errors: PersonFormErrors = {
    fullName: clientErrors.fullName ?? serverFieldErrors.fullName,
    gender: clientErrors.gender ?? serverFieldErrors.gender,
    phone: clientErrors.phone ?? serverFieldErrors.phone,
    email: clientErrors.email ?? serverFieldErrors.email,
    nationalId: clientErrors.nationalId ?? serverNationalIdError,
  }

  // Field errors are shown next to their inputs; anything else becomes a
  // form-level alert instead of duplicating the message in both places.
  const hasFieldErrors = Boolean(
    errors.fullName || errors.gender || errors.phone || errors.email || errors.nationalId,
  )
  const generalError = serverError && !hasFieldErrors ? serverError.message : null

  function patch(changes: Partial<PersonFormValues>) {
    setValues((current) => ({ ...current, ...changes }))
    setClientErrors((current) => {
      const next = { ...current }
      for (const field of Object.keys(changes) as (keyof PersonFormValues)[]) {
        delete next[field]
      }
      return next
    })
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const nextErrors = validatePerson(values)
    setClientErrors(nextErrors)
    if (Object.keys(nextErrors).length > 0) return
    onSubmit(toPersonRequest(values))
  }

  return (
    <Form className="flex max-w-xl flex-col gap-5" onSubmit={handleSubmit}>
      <TextField
        value={values.fullName}
        onChange={(fullName) => patch({ fullName })}
        isInvalid={Boolean(errors.fullName)}
      >
        <Label>Họ tên</Label>
        <Input placeholder="Ví dụ: Nguyễn Văn A" autoComplete="off" />
        <FieldError>{errors.fullName}</FieldError>
      </TextField>

      <Select
        selectedKey={values.gender ?? ''}
        onSelectionChange={(key) =>
          patch({ gender: key === '' ? null : (String(key) as PersonFormValues['gender']) })
        }
        isInvalid={Boolean(errors.gender)}
      >
        <Label>Giới tính</Label>
        <Select.Trigger>
          <Select.Value />
          <Select.Indicator />
        </Select.Trigger>
        <Select.Popover>
          <ListBox>
            {GENDER_OPTIONS.map((option) => (
              <ListBox.Item key={option.id} id={option.id}>
                {option.label}
              </ListBox.Item>
            ))}
          </ListBox>
        </Select.Popover>
        <FieldError>{errors.gender}</FieldError>
      </Select>

      <TextField
        value={values.nationalId ?? ''}
        onChange={(nationalId) => patch({ nationalId: nationalId || null })}
        isInvalid={Boolean(errors.nationalId)}
      >
        <Label>Số CCCD</Label>
        <Input placeholder="12 chữ số" autoComplete="off" />
        <Description>Căn cước công dân gồm đúng 12 chữ số.</Description>
        <FieldError>{errors.nationalId}</FieldError>
      </TextField>

      <TextField
        value={values.phone ?? ''}
        onChange={(phone) => patch({ phone: phone || null })}
        isInvalid={Boolean(errors.phone)}
      >
        <Label>Số điện thoại</Label>
        <Input placeholder="Ví dụ: 0912 345 678" autoComplete="off" />
        <FieldError>{errors.phone}</FieldError>
      </TextField>

      <TextField
        value={values.email ?? ''}
        onChange={(email) => patch({ email: email || null })}
        isInvalid={Boolean(errors.email)}
        type="email"
      >
        <Label>Email</Label>
        <Input placeholder="Ví dụ: nguyen@example.com" autoComplete="off" />
        <FieldError>{errors.email}</FieldError>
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
        <Link to="/people" className={buttonVariants({ variant: 'ghost' })}>
          Hủy
        </Link>
      </div>
    </Form>
  )
}
