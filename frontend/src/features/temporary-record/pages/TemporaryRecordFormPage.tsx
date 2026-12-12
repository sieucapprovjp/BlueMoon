import { Toast } from '@heroui/react'
import { useNavigate } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { TemporaryRecordForm } from '../components/TemporaryRecordForm'
import { KIND_COPY } from '../format'
import { useRegisterTemporaryRecord } from '../queries/temporaryRecordQueries'
import type {
  TemporaryAbsenceRequest,
  TemporaryRecordKind,
  TemporaryResidenceRequest,
} from '../types/temporaryRecord'

interface TemporaryRecordFormPageProps {
  kind: TemporaryRecordKind
}

export function TemporaryRecordFormPage({ kind }: TemporaryRecordFormPageProps) {
  const copy = KIND_COPY[kind]
  const navigate = useNavigate()
  const absence = useRegisterTemporaryRecord('absence')
  const residence = useRegisterTemporaryRecord('residence')
  const mutation = kind === 'absence' ? absence : residence
  const serverError = mutation.error ? toApiError(mutation.error) : null

  function handleSubmit(request: TemporaryAbsenceRequest | TemporaryResidenceRequest) {
    const onSuccess = () => {
      Toast.toast.success(`Đã đăng ký ${copy.noun}.`)
      void navigate(copy.listPath)
    }
    if (kind === 'absence') {
      absence.mutate(request as TemporaryAbsenceRequest, { onSuccess })
    } else {
      residence.mutate(request as TemporaryResidenceRequest, { onSuccess })
    }
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-col gap-1">
        <h1 className="text-2xl font-semibold">{`Đăng ký ${copy.title.toLowerCase()}`}</h1>
        <p className="text-default-500">
          Chọn cư dân, nhập mã hộ và khoảng thời gian. Hệ thống kiểm tra tư cách thành viên và trùng
          lặp khi lưu.
        </p>
      </header>
      <TemporaryRecordForm
        kind={kind}
        isSubmitting={mutation.isPending}
        serverError={serverError}
        onSubmit={handleSubmit}
      />
    </div>
  )
}
