import { Alert, Button, Chip, Skeleton, Table } from '@heroui/react'
import { Link, useParams } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { formatDate } from '@/lib/format/date'
import { ResidentAccountInvitation } from '@/features/resident-account/ResidentAccountInvitation'
import {
  AddMemberDialog,
  CloseHouseholdDialog,
  EndMemberDialog,
  TransferHeadDialog,
} from '../components/HouseholdActions'
import { HOUSEHOLD_STATUS_LABELS } from '../format'
import { useHousehold, useHouseholdHeadHistory } from '../queries/householdQueries'

export function HouseholdDetailPage() {
  const { householdId = '' } = useParams()
  const query = useHousehold(householdId)
  const history = useHouseholdHeadHistory(householdId)
  const household = query.data

  if (query.isPending) {
    return (
      <div className="p-6" role="status" aria-label="Đang tải hộ gia đình">
        <Skeleton className="h-24 w-full rounded-md" />
      </div>
    )
  }
  if (query.error || !household) {
    const error = toApiError(query.error)
    return (
      <div className="flex flex-col gap-4 p-6">
        <Alert status="danger">
          <Alert.Content>
            <Alert.Title>Không tải được hộ gia đình</Alert.Title>
            <Alert.Description>{error.message}</Alert.Description>
          </Alert.Content>
          <Button size="sm" variant="secondary" onPress={() => query.refetch()}>
            Thử lại
          </Button>
        </Alert>
        <Link to="/households">Quay lại danh sách</Link>
      </div>
    )
  }

  const active = household.status === 'ACTIVE'
  const currentMembers = household.members.filter((member) => !member.endDate)

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div className="flex flex-col gap-1">
          <h1 className="text-2xl font-semibold">
            {`Hộ của ${household.currentHead?.fullName ?? 'chưa có chủ hộ'}`}
          </h1>
          <p className="text-default-500">
            Căn hộ: {household.currentOccupancy?.apartmentCode ?? 'chưa gán'} ·{' '}
            {household.activeMemberCount} thành viên hiện tại
          </p>
          <Chip size="sm" variant="soft" color={active ? 'success' : 'default'}>
            <Chip.Label>{HOUSEHOLD_STATUS_LABELS[household.status]}</Chip.Label>
          </Chip>
          {household.closeReason ? (
            <p className="text-default-500 text-sm">Lý do đóng: {household.closeReason}</p>
          ) : null}
        </div>
        {active ? (
          <div className="flex flex-wrap gap-2">
            <AddMemberDialog householdId={household.id} />
            <TransferHeadDialog householdId={household.id} />
            <CloseHouseholdDialog householdId={household.id} />
          </div>
        ) : null}
      </header>

      {active && household.currentHead ? (
        <ResidentAccountInvitation householdId={household.id} />
      ) : (
        <section className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-default p-4">
          <div className="flex flex-col gap-1">
            <h2 className="font-medium">Tài khoản đại diện hộ</h2>
            <p className="text-default-500 text-sm">
              {active
                ? 'Hộ chưa có chủ hộ hiện tại nên chưa thể gửi lời mời cư dân.'
                : 'Chỉ có thể mời tài khoản cư dân cho hộ đang hoạt động.'}
            </p>
          </div>
        </section>
      )}

      <section className="flex flex-col gap-2">
        <h2 className="text-lg font-medium">Thành viên</h2>
        <Table>
          <Table.ScrollContainer>
            <Table.Content aria-label="Thành viên của hộ">
              <Table.Header>
                <Table.Column isRowHeader>Họ tên</Table.Column>
                <Table.Column>Vai trò</Table.Column>
                <Table.Column>Bắt đầu</Table.Column>
                <Table.Column>Kết thúc</Table.Column>
                <Table.Column>Thao tác</Table.Column>
              </Table.Header>
              <Table.Body>
                {household.members.map((member) => (
                  <Table.Row key={member.id} id={member.id}>
                    <Table.Cell>{member.fullName}</Table.Cell>
                    <Table.Cell>{member.isCurrentHead ? 'Chủ hộ' : 'Thành viên'}</Table.Cell>
                    <Table.Cell>{formatDate(member.startDate)}</Table.Cell>
                    <Table.Cell>{formatDate(member.endDate)}</Table.Cell>
                    <Table.Cell>
                      {active && !member.endDate && !member.isCurrentHead ? (
                        <EndMemberDialog householdId={household.id} member={member} />
                      ) : null}
                    </Table.Cell>
                  </Table.Row>
                ))}
              </Table.Body>
            </Table.Content>
          </Table.ScrollContainer>
        </Table>
        {currentMembers.length === 0 ? (
          <p className="text-default-500 text-sm">Hộ hiện không có thành viên.</p>
        ) : null}
      </section>

      <section className="flex flex-col gap-2">
        <h2 className="text-lg font-medium">Lịch sử chủ hộ</h2>
        <ul className="text-sm">
          {(history.data ?? []).map((term) => (
            <li key={term.id}>
              {term.fullName}: {formatDate(term.startDate)} – {formatDate(term.endDate)}
            </li>
          ))}
        </ul>
      </section>
    </div>
  )
}
