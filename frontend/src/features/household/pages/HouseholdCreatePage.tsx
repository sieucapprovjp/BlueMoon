import { Alert, Button, FieldError, Form, Input, Label, TextField, Toast } from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { PersonPicker } from '@/features/temporary-record/components/PersonPicker'
import { toApiError } from '@/lib/api/errors'
import { useCreateHousehold } from '../queries/householdQueries'
import {
  EMPTY_CREATE_VALUES,
  todayInBuildingZone,
  toCreateRequest,
  validateCreateHousehold,
  type CreateHouseholdErrors,
} from '../validation'

export function HouseholdCreatePage() {
  const navigate = useNavigate()
  const mutation = useCreateHousehold()
  const [values, setValues] = useState(EMPTY_CREATE_VALUES)
  const [errors, setErrors] = useState<CreateHouseholdErrors>({})
  const serverError = mutation.error ? toApiError(mutation.error) : null

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (mutation.isPending) return
    const found = validateCreateHousehold(values, todayInBuildingZone())
    setErrors(found)
    if (Object.keys(found).length > 0) return
    mutation.mutate(toCreateRequest(values), {
      onSuccess: (household) => {
        Toast.toast.success('Đã tạo hộ gia đình.')
        void navigate(`/households/${household.id}`)
      },
    })
  }

  function setMember(index: number, personId: string) {
    setValues((current) => ({
      ...current,
      memberPersonIds: current.memberPersonIds.map((id, i) => (i === index ? personId : id)),
    }))
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-col gap-1">
        <h1 className="text-2xl font-semibold">Tạo hộ gia đình</h1>
        <p className="text-default-500">
          Chọn chủ hộ và các thành viên ban đầu. Mỗi cư dân chỉ thuộc một hộ tại một thời điểm.
        </p>
      </header>
      <Form
        className="flex max-w-xl flex-col gap-5"
        validationBehavior="aria"
        onSubmit={handleSubmit}
      >
        <PersonPicker
          label="Chủ hộ"
          value={values.headPersonId}
          onChange={(headPersonId) => setValues((current) => ({ ...current, headPersonId }))}
          activeOnly
          error={errors.headPersonId}
        />
        <TextField
          value={values.startDate}
          onChange={(startDate) => setValues((current) => ({ ...current, startDate }))}
          type="date"
          isInvalid={Boolean(errors.startDate)}
        >
          <Label>Ngày bắt đầu</Label>
          <Input />
          <FieldError>{errors.startDate}</FieldError>
        </TextField>

        {values.memberPersonIds.map((personId, index) => (
          <PersonPicker
            key={index}
            label={`Thành viên ${index + 1}`}
            value={personId}
            onChange={(id) => setMember(index, id)}
            activeOnly
          />
        ))}
        {errors.memberPersonIds ? (
          <p className="text-sm text-danger">{errors.memberPersonIds}</p>
        ) : null}
        <Button
          variant="secondary"
          onPress={() =>
            setValues((current) => ({
              ...current,
              memberPersonIds: [...current.memberPersonIds, ''],
            }))
          }
        >
          Thêm thành viên
        </Button>

        {serverError ? (
          <Alert status="danger">
            <Alert.Content>
              <Alert.Description>{serverError.message}</Alert.Description>
            </Alert.Content>
          </Alert>
        ) : null}
        <Button type="submit" variant="primary" isDisabled={mutation.isPending}>
          {mutation.isPending ? 'Đang lưu…' : 'Tạo hộ gia đình'}
        </Button>
      </Form>
    </div>
  )
}
