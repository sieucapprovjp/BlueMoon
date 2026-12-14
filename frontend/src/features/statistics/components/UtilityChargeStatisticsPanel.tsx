import { UTILITY_TYPE_LABELS, UTILITY_TYPE_OPTIONS } from '@/features/utility-charge/format'
import type { UtilityType } from '@/features/utility-charge/types/utilityCharge'
import { useUtilityChargeStatistics } from '../queries/statisticsQueries'
import type { UtilityChargeStatisticsRow } from '../types/statistics'
import { FamilyStatisticsPanel } from './FamilyStatisticsPanel'

function useUtilityStatistics({
  code,
  ...range
}: {
  monthFrom?: string
  monthTo?: string
  code?: string
}) {
  return useUtilityChargeStatistics({
    ...range,
    ...(code ? { utilityType: code as UtilityType } : {}),
  })
}

export function UtilityChargeStatisticsPanel({
  initial,
}: {
  initial: { monthFrom: string; monthTo: string }
}) {
  return (
    <FamilyStatisticsPanel<UtilityChargeStatisticsRow>
      title="Thu phí tiện ích theo tháng"
      ariaLabel="Thống kê phí tiện ích"
      tableLabel="Thu phí tiện ích theo tháng và loại"
      codeLabel="Loại tiện ích"
      allCodesLabel="Tất cả loại"
      codeOptions={UTILITY_TYPE_OPTIONS}
      codeLabels={UTILITY_TYPE_LABELS}
      initial={initial}
      loadingLabel="Đang tải thống kê phí tiện ích"
      errorTitle="Không tải được thống kê phí tiện ích"
      emptyText="Không có khoản phí tiện ích nào trong khoảng đã chọn."
      rowKey={(row) => `${row.serviceMonth}-${row.utilityType}`}
      rowMonth={(row) => row.serviceMonth}
      rowCode={(row) => row.utilityType}
      useStatistics={useUtilityStatistics}
    />
  )
}
