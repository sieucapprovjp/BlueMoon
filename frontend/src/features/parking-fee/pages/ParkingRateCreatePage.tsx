import { Toast } from '@heroui/react'
import { useNavigate } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { ParkingRateForm } from '../components/ParkingRateForm'
import { useCreateParkingRate } from '../queries/parkingFeeQueries'
import type { ParkingRateRequest } from '../types/parkingFee'

export function ParkingRateCreatePage() {
  const navigate = useNavigate()
  const create = useCreateParkingRate()
  const serverError = create.error ? toApiError(create.error) : null

  function handleSubmit(request: ParkingRateRequest) {
    create.mutate(request, {
      onSuccess: () => {
        Toast.toast.success('Đã thêm mức phí gửi xe.')
        void navigate('/parking-rates')
      },
    })
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-col gap-1">
        <h1 className="text-2xl font-semibold">Thêm mức phí gửi xe</h1>
        <p className="text-default-500">
          Khoảng thời gian không được trùng với mức phí khác của cùng loại xe; để trống tháng kết
          thúc nếu mức phí áp dụng cho đến khi thay đổi.
        </p>
      </header>
      <ParkingRateForm
        isSubmitting={create.isPending}
        serverError={serverError}
        onSubmit={handleSubmit}
      />
    </div>
  )
}
