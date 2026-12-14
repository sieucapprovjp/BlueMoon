import { Toast } from '@heroui/react'
import { useNavigate, useSearchParams } from 'react-router'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { toApiError } from '@/lib/api/errors'
import { UtilityNoticeForm } from '../components/UtilityNoticeForm'
import {
  useCreateUtilityNotice,
  useReplaceUtilityNotice,
  useUtilityNotice,
} from '../queries/utilityChargeQueries'
import type { UtilityNoticeRequest } from '../types/utilityCharge'

/** `?replaces=<noticeId>` pre-fills the form from an existing notice and posts a replacement. */
export function UtilityNoticeCreatePage() {
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const replaces = params.get('replaces') ?? undefined
  const original = useUtilityNotice(replaces)
  const create = useCreateUtilityNotice()
  const replace = useReplaceUtilityNotice(replaces ?? '')
  const active = replaces ? replace : create
  const serverError = active.error ? toApiError(active.error) : null

  function handleSubmit(request: UtilityNoticeRequest, reason?: string) {
    const done = () => {
      Toast.toast.success(
        replaces ? 'Đã thay thế thông báo tiện ích.' : 'Đã ghi thông báo tiện ích.',
      )
      void navigate('/utility-notices')
    }
    if (replaces && reason) replace.mutate({ ...request, reason }, { onSuccess: done })
    else create.mutate(request, { onSuccess: done })
  }

  const header = (
    <header className="flex flex-col gap-1">
      <h1 className="text-2xl font-semibold">
        {replaces ? 'Thông báo tiện ích thay thế' : 'Ghi thông báo tiện ích'}
      </h1>
      <p className="text-default-500">
        Nhập đúng số tiền ghi trên thông báo của nhà cung cấp. Chủ sở hữu chịu phí là chủ căn hộ vào
        ngày ghi thông báo. Ghi lại cùng thông báo sẽ không tạo thêm khoản phí.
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
  const source = replaces ? original.data : undefined
  return (
    <div className="flex flex-col gap-6 p-6">
      {header}
      <UtilityNoticeForm
        // A replacement starts from the existing notice's facts; the clerk fixes what was wrong.
        key={source?.id ?? 'new'}
        {...(source
          ? {
              initial: {
                apartmentId: source.apartmentId,
                utilityType: source.utilityType,
                serviceMonth: source.serviceMonth,
                provider: source.provider,
                providerReference: source.providerReference ?? '',
                amount: source.amount,
                readingFrom: source.readingFrom ?? undefined,
                readingTo: source.readingTo ?? undefined,
              },
              replaces: source,
            }
          : {})}
        isSubmitting={active.isPending}
        serverError={serverError}
        onSubmit={handleSubmit}
      />
    </div>
  )
}
