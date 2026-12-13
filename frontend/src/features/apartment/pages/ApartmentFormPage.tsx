import { Alert, Button, Skeleton, Toast, buttonVariants } from '@heroui/react'
import { Link, useNavigate, useParams } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { ApartmentForm } from '../components/ApartmentForm'
import { useApartment, useCreateApartment, useUpdateApartment } from '../queries/apartmentQueries'
import type { ApartmentRequest } from '../types/apartment'
import { EMPTY_FORM_VALUES } from '../validation'

export function ApartmentFormPage() {
  const { id } = useParams<{ id: string }>()
  const isEdit = Boolean(id)
  const navigate = useNavigate()

  const apartmentQuery = useApartment(id)
  const createApartment = useCreateApartment()
  const updateApartment = useUpdateApartment(id ?? '')
  const mutation = isEdit ? updateApartment : createApartment

  const loadError = apartmentQuery.error ? toApiError(apartmentQuery.error) : null
  const serverError = mutation.error ? toApiError(mutation.error) : null

  function handleSubmit(request: ApartmentRequest) {
    mutation.mutate(request, {
      onSuccess: (apartment) => {
        Toast.toast.success(
          isEdit ? 'Đã cập nhật căn hộ.' : 'Đã thêm căn hộ mới. Hãy gán chủ sở hữu đầu tiên.',
        )
        // A new apartment cannot be billed until it has an owner, which is assigned on its detail page.
        void navigate(isEdit ? '/apartments' : `/apartments/${apartment.id}`)
      },
    })
  }

  function renderContent() {
    if (isEdit && apartmentQuery.isPending) {
      return (
        <div className="flex flex-col gap-3" role="status" aria-label="Đang tải căn hộ">
          {Array.from({ length: 4 }, (_, index) => (
            <Skeleton key={index} className="h-10 w-full rounded-md" />
          ))}
        </div>
      )
    }

    if (loadError) {
      return (
        <Alert status="danger">
          <Alert.Content>
            <Alert.Title>Không tải được căn hộ</Alert.Title>
            <Alert.Description>{loadError.message}</Alert.Description>
          </Alert.Content>
          {loadError.status === 404 ? (
            <Link to="/apartments" className={buttonVariants({ variant: 'secondary', size: 'sm' })}>
              Về danh sách
            </Link>
          ) : (
            <Button size="sm" variant="secondary" onPress={() => apartmentQuery.refetch()}>
              Thử lại
            </Button>
          )}
        </Alert>
      )
    }

    const apartment = apartmentQuery.data
    return (
      <ApartmentForm
        initialValues={
          apartment
            ? {
                code: apartment.code,
                floor: apartment.floor,
                areaSquareMeters: apartment.areaSquareMeters,
              }
            : EMPTY_FORM_VALUES
        }
        submitLabel={isEdit ? 'Lưu thay đổi' : 'Thêm căn hộ'}
        isSubmitting={mutation.isPending}
        serverError={serverError}
        onSubmit={handleSubmit}
      />
    )
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-col gap-1">
        <h1 className="text-2xl font-semibold">{isEdit ? 'Sửa căn hộ' : 'Thêm căn hộ'}</h1>
        <p className="text-default-500">
          Căn hộ cần mã duy nhất, tầng từ 1 đến 30 và diện tích lớn hơn 0.
        </p>
      </header>
      {renderContent()}
    </div>
  )
}
