import { Alert, Button, Skeleton, buttonVariants } from '@heroui/react'
import { Link, useParams } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { OccupancyDialog, OwnerTransferDialog } from '../components/ApartmentRelationshipDialogs'
import { OccupancyStatusChip } from '../components/OccupancyStatusChip'
import { useApartment, useOwnershipHistory } from '../queries/apartmentQueries'

export function ApartmentDetailPage() {
  const { id } = useParams<{ id: string }>()
  const apartmentQuery = useApartment(id)
  const historyQuery = useOwnershipHistory(id)
  const apartment = apartmentQuery.data
  const openPeriod = historyQuery.data?.find((period) => !period.endDate)

  if (apartmentQuery.isPending) {
    return <Skeleton className="m-6 h-40 rounded-xl" aria-label="Đang tải căn hộ" />
  }

  if (apartmentQuery.error || !apartment) {
    return (
      <div className="flex flex-col gap-4 p-6">
        <Alert status="danger">
          <Alert.Content>
            <Alert.Title>Không tải được căn hộ</Alert.Title>
            <Alert.Description>{toApiError(apartmentQuery.error).message}</Alert.Description>
          </Alert.Content>
        </Alert>
        <Button variant="secondary" onPress={() => apartmentQuery.refetch()}>
          Thử lại
        </Button>
        <Link to="/apartments">Về danh sách căn hộ</Link>
      </div>
    )
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <Link to="/apartments" className="text-sm underline">
            Về danh sách căn hộ
          </Link>
          <h1 className="mt-2 text-2xl font-semibold">Căn hộ {apartment.code}</h1>
        </div>
        <Link
          to={`/apartments/${apartment.id}/edit`}
          className={buttonVariants({ variant: 'secondary' })}
        >
          Sửa căn hộ
        </Link>
      </header>
      <dl className="grid gap-4 rounded-xl border border-default p-4 sm:grid-cols-2">
        <div>
          <dt className="text-default-500">Tầng</dt>
          <dd>{apartment.floor}</dd>
        </div>
        <div>
          <dt className="text-default-500">Diện tích</dt>
          <dd>{apartment.areaSquareMeters} m²</dd>
        </div>
        <div>
          <dt className="text-default-500">Trạng thái sử dụng</dt>
          <dd>{apartment.retiredAt ? 'Đã ngưng' : 'Đang sử dụng'}</dd>
        </div>
        <div>
          <dt className="text-default-500">Cư trú</dt>
          <dd>
            <OccupancyStatusChip status={apartment.occupancyStatus} />
          </dd>
        </div>
        <div>
          <dt className="text-default-500">Chủ sở hữu hiện tại</dt>
          <dd>
            {apartment.currentOwner ? (
              <Link className="underline" to={`/people/${apartment.currentOwner.id}/edit`}>
                {apartment.currentOwner.id}
              </Link>
            ) : (
              'Chưa có chủ sở hữu hiện tại'
            )}
          </dd>
        </div>
        <div>
          <dt className="text-default-500">Hộ gia đình hiện tại</dt>
          <dd>{apartment.currentHousehold?.id ?? 'Chưa có hộ đang cư trú'}</dd>
        </div>
      </dl>
      {apartment.retiredAt ? (
        <p>Căn hộ đã ngừng sử dụng.</p>
      ) : (
        <div className="flex flex-wrap gap-3">
          {openPeriod ? (
            <OwnerTransferDialog apartment={apartment} openPeriodStart={openPeriod.startDate} />
          ) : historyQuery.data?.length === 0 ? (
            // A never-owned apartment cannot be billed until it has a first owner.
            <OwnerTransferDialog apartment={apartment} />
          ) : null}
          {apartment.currentHousehold ? (
            <OccupancyDialog apartment={apartment} action="end" />
          ) : (
            <OccupancyDialog apartment={apartment} action="start" />
          )}
        </div>
      )}
      <section className="flex flex-col gap-3" aria-labelledby="ownership-history">
        <h2 id="ownership-history" className="text-xl font-semibold">
          Lịch sử sở hữu
        </h2>
        {historyQuery.isPending ? <p role="status">Đang tải lịch sử sở hữu…</p> : null}
        {historyQuery.error ? (
          <Alert status="danger">
            <Alert.Content>
              <Alert.Description>Không tải được lịch sử sở hữu.</Alert.Description>
            </Alert.Content>
            <Button variant="secondary" onPress={() => historyQuery.refetch()}>
              Thử lại lịch sử
            </Button>
          </Alert>
        ) : null}
        {historyQuery.data?.length === 0 ? <p>Chưa có lịch sử sở hữu.</p> : null}
        {historyQuery.data && historyQuery.data.length > 0 ? (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-default">
                <tr>
                  <th className="p-3">Chủ sở hữu</th>
                  <th className="p-3">Từ ngày</th>
                  <th className="p-3">Đến trước ngày</th>
                </tr>
              </thead>
              <tbody>
                {historyQuery.data.map((period) => (
                  <tr key={period.id} className="border-b border-default">
                    <td className="p-3">
                      <Link className="underline" to={`/people/${period.ownerId}/edit`}>
                        {period.ownerId}
                      </Link>
                    </td>
                    <td className="p-3">{period.startDate}</td>
                    <td className="p-3">{period.endDate ?? 'Đang mở'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : null}
      </section>
    </div>
  )
}
