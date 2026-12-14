import { Toast } from '@heroui/react'
import { useNavigate } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { businessToday } from '@/lib/format/date'
import { VehicleForm } from '../components/VehicleForm'
import { useRegisterVehicle } from '../queries/vehicleQueries'
import type { VehicleRegisterRequest } from '../types/vehicle'

export function VehicleRegisterPage() {
  const navigate = useNavigate()
  const register = useRegisterVehicle()
  const serverError = register.error ? toApiError(register.error) : null

  function handleSubmit(request: VehicleRegisterRequest) {
    register.mutate(request, {
      onSuccess: (vehicle) => {
        Toast.toast.success(`Đã đăng ký xe ${vehicle.plateNumber}.`)
        void navigate('/vehicles')
      },
    })
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-col gap-1">
        <h1 className="text-2xl font-semibold">Đăng ký xe</h1>
        <p className="text-default-500">
          Hộ gia đình phải đang cư trú tại một căn hộ vào ngày bắt đầu. Một biển số chỉ thuộc một hộ
          tại một thời điểm.
        </p>
      </header>
      <VehicleForm
        today={businessToday()}
        isSubmitting={register.isPending}
        serverError={serverError}
        onSubmit={handleSubmit}
      />
    </div>
  )
}
