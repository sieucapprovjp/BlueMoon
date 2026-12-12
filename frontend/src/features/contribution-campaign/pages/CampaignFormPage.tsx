import { Alert, Button, Skeleton, Toast, buttonVariants } from '@heroui/react'
import { Link, useNavigate, useParams } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { CampaignForm } from '../components/CampaignForm'
import { useCampaign, useCreateCampaign, useUpdateCampaign } from '../queries/campaignQueries'
import type { CampaignRequest } from '../types/campaign'
import { EMPTY_FORM_VALUES } from '../validation'

export function CampaignFormPage() {
  const { id } = useParams<{ id: string }>()
  const isEdit = Boolean(id)
  const navigate = useNavigate()

  const campaignQuery = useCampaign(id)
  const createCampaign = useCreateCampaign()
  const updateCampaign = useUpdateCampaign(id ?? '')
  const mutation = isEdit ? updateCampaign : createCampaign

  const loadError = campaignQuery.error ? toApiError(campaignQuery.error) : null
  const serverError = mutation.error ? toApiError(mutation.error) : null

  function handleSubmit(request: CampaignRequest) {
    mutation.mutate(request, {
      onSuccess: () => {
        Toast.toast.success(isEdit ? 'Đã cập nhật đợt ủng hộ.' : 'Đã tạo đợt ủng hộ.')
        void navigate('/contribution-campaigns')
      },
    })
  }

  function renderContent() {
    if (isEdit && campaignQuery.isPending) {
      return (
        <div className="flex flex-col gap-3" role="status" aria-label="Đang tải đợt ủng hộ">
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
            <Alert.Title>Không tải được đợt ủng hộ</Alert.Title>
            <Alert.Description>{loadError.message}</Alert.Description>
          </Alert.Content>
          {loadError.status === 404 ? (
            <Link
              to="/contribution-campaigns"
              className={buttonVariants({ variant: 'secondary', size: 'sm' })}
            >
              Về danh sách
            </Link>
          ) : (
            <Button size="sm" variant="secondary" onPress={() => campaignQuery.refetch()}>
              Thử lại
            </Button>
          )}
        </Alert>
      )
    }

    const campaign = campaignQuery.data
    if (isEdit && campaign && campaign.status !== 'DRAFT') {
      return (
        <Alert status="warning">
          <Alert.Content>
            <Alert.Title>Không thể sửa đợt này</Alert.Title>
            <Alert.Description>
              Chỉ đợt ở trạng thái bản nháp mới được thay đổi nội dung.
            </Alert.Description>
          </Alert.Content>
          <Link
            to="/contribution-campaigns"
            className={buttonVariants({ variant: 'secondary', size: 'sm' })}
          >
            Về danh sách
          </Link>
        </Alert>
      )
    }

    return (
      <CampaignForm
        initialValues={
          campaign
            ? {
                name: campaign.name,
                description: campaign.description ?? '',
                startDate: campaign.startDate,
                endDate: campaign.endDate,
                targetAmount: campaign.targetAmount,
                suggestedAmount: campaign.suggestedAmount,
              }
            : EMPTY_FORM_VALUES
        }
        submitLabel={isEdit ? 'Lưu thay đổi' : 'Tạo đợt ủng hộ'}
        isSubmitting={mutation.isPending}
        serverError={serverError}
        onSubmit={handleSubmit}
      />
    )
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-col gap-1">
        <h1 className="text-2xl font-semibold">{isEdit ? 'Sửa đợt ủng hộ' : 'Tạo đợt ủng hộ'}</h1>
        <p className="text-default-500">
          Đợt mới luôn ở trạng thái bản nháp. Kích hoạt khi sẵn sàng nhận đóng góp.
        </p>
      </header>
      {renderContent()}
    </div>
  )
}
