import { Toast } from '@heroui/react'
import { useNavigate } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { ContributionReceiptForm } from '../components/ContributionReceiptForm'
import { useCreateContributionReceipt } from '../queries/contributionReceiptQueries'
import type { ContributionReceiptRequest } from '../types/contributionReceipt'

export function ContributionReceiptCreatePage() {
  const navigate = useNavigate()
  const create = useCreateContributionReceipt()
  const serverError = create.error ? toApiError(create.error) : null

  function handleSubmit(request: ContributionReceiptRequest) {
    create.mutate(request, {
      onSuccess: (receipt) => {
        Toast.toast.success(`Đã ghi nhận phiếu ${receipt.receiptNumber}.`)
        void navigate('/contribution-receipts')
      },
    })
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-col gap-1">
        <h1 className="text-2xl font-semibold">Ghi nhận đóng góp</h1>
        <p className="text-default-500">
          Chỉ đợt đang diễn ra mới nhận đóng góp, và hộ phải đang cư trú tại thời điểm nộp tiền.
        </p>
      </header>
      <ContributionReceiptForm
        isSubmitting={create.isPending}
        serverError={serverError}
        onSubmit={handleSubmit}
      />
    </div>
  )
}
