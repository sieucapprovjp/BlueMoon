import { Toast } from '@heroui/react'
import { useNavigate } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { FeeRateForm } from '../components/FeeRateForm'
import { useCreateFeeRate } from '../queries/feeRateQueries'
import type { FeeRateRequest } from '../types/feeRate'
import { EMPTY_FORM_VALUES } from '../validation'

export function FeeRateCreatePage() {
  const navigate = useNavigate()
  const createRate = useCreateFeeRate()
  const serverError = createRate.error ? toApiError(createRate.error) : null

  function handleSubmit(request: FeeRateRequest) {
    createRate.mutate(request, {
      onSuccess: () => {
        Toast.toast.success('Đã thêm mức phí mới.')
        void navigate('/fee-rates')
      },
    })
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-col gap-1">
        <h1 className="text-2xl font-semibold">Thêm mức phí</h1>
        <p className="text-default-500">
          Chọn loại phí, đơn giá và tháng bắt đầu. Các kỳ của cùng một loại phí không được chồng
          lấn.
        </p>
      </header>
      <FeeRateForm
        initialValues={EMPTY_FORM_VALUES}
        submitLabel="Thêm mức phí"
        isSubmitting={createRate.isPending}
        serverError={serverError}
        onSubmit={handleSubmit}
      />
    </div>
  )
}
