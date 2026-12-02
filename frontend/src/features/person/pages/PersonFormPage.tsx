import { Alert, Button, Skeleton, Toast, buttonVariants } from '@heroui/react'
import { Link, useNavigate, useParams } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { PersonForm } from '../components/PersonForm'
import { useCreatePerson, usePerson, useUpdatePerson } from '../queries/personQueries'
import type { PersonRequest } from '../types/person'
import { EMPTY_FORM_VALUES } from '../validation'

export function PersonFormPage() {
  const { id } = useParams<{ id: string }>()
  const isEdit = Boolean(id)
  const navigate = useNavigate()

  const personQuery = usePerson(id)
  const createPerson = useCreatePerson()
  const updatePerson = useUpdatePerson(id ?? '')
  const mutation = isEdit ? updatePerson : createPerson

  const loadError = personQuery.error ? toApiError(personQuery.error) : null
  const serverError = mutation.error ? toApiError(mutation.error) : null

  function handleSubmit(request: PersonRequest) {
    mutation.mutate(request, {
      onSuccess: () => {
        Toast.toast.success(isEdit ? 'Đã cập nhật cư dân.' : 'Đã thêm cư dân mới.')
        void navigate('/people')
      },
    })
  }

  function renderContent() {
    if (isEdit && personQuery.isPending) {
      return (
        <div className="flex flex-col gap-3" role="status" aria-label="Đang tải cư dân">
          {Array.from({ length: 5 }, (_, index) => (
            <Skeleton key={index} className="h-10 w-full rounded-md" />
          ))}
        </div>
      )
    }

    if (loadError) {
      return (
        <Alert status="danger">
          <Alert.Content>
            <Alert.Title>Không tải được cư dân</Alert.Title>
            <Alert.Description>{loadError.message}</Alert.Description>
          </Alert.Content>
          {loadError.status === 404 ? (
            <Link to="/people" className={buttonVariants({ variant: 'secondary', size: 'sm' })}>
              Về danh sách
            </Link>
          ) : (
            <Button size="sm" variant="secondary" onPress={() => personQuery.refetch()}>
              Thử lại
            </Button>
          )}
        </Alert>
      )
    }

    const p = personQuery.data
    return (
      <PersonForm
        initialValues={
          p
            ? {
                fullName: p.fullName,
                gender: p.gender ?? null,
                phone: p.phone ?? null,
                email: p.email ?? null,
                nationalId: p.nationalId ?? null,
              }
            : EMPTY_FORM_VALUES
        }
        submitLabel={isEdit ? 'Lưu thay đổi' : 'Thêm cư dân'}
        isSubmitting={mutation.isPending}
        serverError={serverError}
        onSubmit={handleSubmit}
      />
    )
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-col gap-1">
        <h1 className="text-2xl font-semibold">{isEdit ? 'Sửa cư dân' : 'Thêm cư dân'}</h1>
        <p className="text-default-500">
          Họ tên là bắt buộc. Số CCCD phải gồm đúng 12 chữ số nếu được cung cấp.
        </p>
      </header>
      {renderContent()}
    </div>
  )
}
