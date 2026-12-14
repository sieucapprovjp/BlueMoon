import { Alert, Toast } from '@heroui/react'
import { useNavigate, useSearchParams } from 'react-router'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { toApiError } from '@/lib/api/errors'
import { UtilityNoticeForm } from '../components/UtilityNoticeForm'
import { useCreateUtilityNotice, useUtilityNotice } from '../queries/utilityChargeQueries'
import type { UtilityNoticeRequest } from '../types/utilityCharge'

/** `?replaces=<noticeId>` pre-fills the form from a voided notice and links the replacement. */
export function UtilityNoticeCreatePage() {
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const replaces = params.get('replaces') ?? undefined
  const original = useUtilityNotice(replaces)
  const create = useCreateUtilityNotice()
  const serverError = create.error ? toApiError(create.error) : null

  function handleSubmit(request: UtilityNoticeRequest) {
    create.mutate(request, {
      onSuccess: () => {
        Toast.toast.success('Đã ghi thông báo tiện ích.')
        void navigate('/utility-notices')
      },
    })
  }

  const header = (
    <header className="flex flex-col gap-1">
      <h1 className="text-2xl font-semibold">
        {replaces ? 'Thông báo tiện ích thay thế' : 'Ghi thông báo tiện ích'}
      </h1>
      <p className="text-default-500">
        Nhập đúng số tiền ghi trên thông báo của nhà cung cấp. Chủ sở hữu chịu phí là chủ căn hộ vào
        ngày ghi thông báo.
      </p>
    </header>
  )

  if (replaces && original.isPending) {
    return (
      <div className="flex flex-col gap-6 p-6">
        {header}
        <LoadingRows label="Đang tải thông báo cần thay thế" />
      </div>
    )
  }
  if (replaces && (original.error || !original.data)) {
    return (
      <div className="flex flex-col gap-6 p-6">
        {header}
        <ErrorBanner
          title="Không tải được thông báo cần thay thế"
          error={toApiError(original.error)}
          onRetry={() => void original.refetch()}
        />
      </div>
    )
  }
  if (replaces && original.data && original.data.lifecycleStatus !== 'VOID') {
    return (
      <div className="flex flex-col gap-6 p-6">
        {header}
        <Alert status="warning">
          <Alert.Content>
            <Alert.Description>
              Chỉ thông báo đã hủy mới được thay thế. Hãy hủy thông báo này trước.
            </Alert.Description>
          </Alert.Content>
        </Alert>
      </div>
    )
  }

  const source = replaces ? original.data : undefined
  return (
    <div className="flex flex-col gap-6 p-6">
      {header}
      <UtilityNoticeForm
        // A replacement starts from the voided notice's facts; the clerk fixes what was wrong.
        key={source?.id ?? 'new'}
        {...(source
          ? {
              initial: {
                apartmentId: source.apartmentId,
                utilityType: source.utilityType,
                serviceMonth: source.serviceMonth,
                provider: source.provider,
                providerReference: source.providerReference ?? '',
                amount: source.amountVnd,
                dueDate: source.dueDate,
                readingFrom: source.readingFrom,
                readingTo: source.readingTo,
              },
              replacesNoticeId: source.id,
            }
          : {})}
        isSubmitting={create.isPending}
        serverError={serverError}
        onSubmit={handleSubmit}
      />
    </div>
  )
}
