import { Chip, Table, buttonVariants } from '@heroui/react'
import { Link } from 'react-router'
import { HOUSEHOLD_STATUS_LABELS } from '../format'
import type { Household } from '../types/household'

export function HouseholdTable({ items }: { items: Household[] }) {
  return (
    <Table>
      <Table.ScrollContainer>
        <Table.Content aria-label="Danh sách hộ gia đình">
          <Table.Header>
            <Table.Column isRowHeader>Chủ hộ</Table.Column>
            <Table.Column>Căn hộ</Table.Column>
            <Table.Column>Thành viên</Table.Column>
            <Table.Column>Trạng thái</Table.Column>
            <Table.Column>Thao tác</Table.Column>
          </Table.Header>
          <Table.Body>
            {items.map((household) => (
              <Table.Row key={household.id} id={household.id}>
                <Table.Cell>{household.currentHead?.fullName ?? '—'}</Table.Cell>
                <Table.Cell>{household.currentOccupancy?.apartmentCode ?? 'Chưa gán'}</Table.Cell>
                <Table.Cell>{household.activeMemberCount}</Table.Cell>
                <Table.Cell>
                  <Chip
                    size="sm"
                    variant="soft"
                    color={household.status === 'ACTIVE' ? 'success' : 'default'}
                  >
                    <Chip.Label>{HOUSEHOLD_STATUS_LABELS[household.status]}</Chip.Label>
                  </Chip>
                </Table.Cell>
                <Table.Cell>
                  <Link
                    to={`/households/${household.id}`}
                    className={buttonVariants({ variant: 'secondary', size: 'sm' })}
                  >
                    Chi tiết
                  </Link>
                </Table.Cell>
              </Table.Row>
            ))}
          </Table.Body>
        </Table.Content>
      </Table.ScrollContainer>
    </Table>
  )
}
