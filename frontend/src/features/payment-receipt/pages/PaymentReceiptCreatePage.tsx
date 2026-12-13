import { Toast } from '@heroui/react'
import { useNavigate, useSearchParams } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { PaymentReceiptForm } from '../components/PaymentReceiptForm'
import { useCreatePaymentReceipt } from '../queries/paymentReceiptQueries'
import type { PaymentReceiptRequest } from '../types/paymentReceipt'

export function PaymentReceiptCreatePage() {
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const create = useCreatePaymentReceipt()
  const serverError = create.error ? toApiError(create.error) : null

  function handleSubmit(request: PaymentReceiptRequest) {
    create.mutate(request, {
      onSuccess: (receipt) => {
        Toast.toast.success(`Đã lập phiếu thu ${receipt.receiptNumber}.`)
        void navigate('/payment-receipts')
      },
    })
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-col gap-1">
        <h1 className="text-2xl font-semibold">Lập phiếu thu</h1>
        <p className="text-default-500">
          Một phiếu có thể thu một phần và nhiều khoản phí; không được thu vượt số còn lại của từng
          khoản.
        </p>
      </header>
      <PaymentReceiptForm
        initialMonth={params.get('month') ?? undefined}
        isSubmitting={create.isPending}
        serverError={serverError}
        onSubmit={handleSubmit}
      />
    </div>
  )
}
