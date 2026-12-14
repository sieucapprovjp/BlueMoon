import { PARKING_FEE_LABELS, PARKING_FEE_OPTIONS } from '@/features/parking-fee/format'
import type { ParkingFeeCode } from '@/features/parking-fee/types/parkingFee'
import { useParkingFeeStatistics } from '../queries/statisticsQueries'
import type { ParkingFeeStatisticsRow } from '../types/statistics'
import { FamilyStatisticsPanel } from './FamilyStatisticsPanel'

function useParkingStatistics({
  code,
  ...range
}: {
  monthFrom?: string
  monthTo?: string
  code?: string
}) {
  return useParkingFeeStatistics({
    ...range,
    ...(code ? { feeCode: code as ParkingFeeCode } : {}),
  })
}

export function ParkingFeeStatisticsPanel({
  initial,
}: {
  initial: { monthFrom: string; monthTo: string }
}) {
  return (
    <FamilyStatisticsPanel<ParkingFeeStatisticsRow>
      title="Thu phí gửi xe theo tháng"
      ariaLabel="Thống kê phí gửi xe"
      tableLabel="Thu phí gửi xe theo tháng và loại xe"
      codeLabel="Loại xe"
      allCodesLabel="Tất cả loại xe"
      codeOptions={PARKING_FEE_OPTIONS}
      codeLabels={PARKING_FEE_LABELS}
      initial={initial}
      loadingLabel="Đang tải thống kê phí gửi xe"
      errorTitle="Không tải được thống kê phí gửi xe"
      emptyText="Không có kỳ thu phí gửi xe nào trong khoảng đã chọn."
      rowKey={(row) => `${row.billingMonth}-${row.feeCode}`}
      rowMonth={(row) => row.billingMonth}
      rowCode={(row) => row.feeCode}
      useStatistics={useParkingStatistics}
    />
  )
}
