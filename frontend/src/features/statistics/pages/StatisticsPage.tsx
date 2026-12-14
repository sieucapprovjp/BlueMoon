import { ContributionStatisticsPanel } from '../components/ContributionStatisticsPanel'
import { MandatoryFeeStatisticsPanel } from '../components/MandatoryFeeStatisticsPanel'
import { ParkingFeeStatisticsPanel } from '../components/ParkingFeeStatisticsPanel'
import { UtilityChargeStatisticsPanel } from '../components/UtilityChargeStatisticsPanel'
import { defaultYearRange } from '../format'

export function StatisticsPage() {
  // The building date, not the browser's UTC date, decides which year is "current".
  const year = Number(
    new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric' }).format(
      new Date(),
    ),
  )
  return (
    <div className="flex flex-col gap-10 p-6">
      <header className="flex flex-col gap-1">
        <h1 className="text-2xl font-semibold">Thống kê thu phí</h1>
        <p className="text-default-500">
          Số liệu tính trực tiếp từ các phiếu thu chưa hoàn tác; phiếu đã hoàn tác và khoản phí đã
          hủy không được tính.
        </p>
      </header>
      <MandatoryFeeStatisticsPanel initial={defaultYearRange(year)} />
      <ParkingFeeStatisticsPanel initial={defaultYearRange(year)} />
      <UtilityChargeStatisticsPanel initial={defaultYearRange(year)} />
      <ContributionStatisticsPanel />
    </div>
  )
}
