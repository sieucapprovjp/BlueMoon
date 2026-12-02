import { Chip, Table, buttonVariants } from '@heroui/react'
import { Link } from 'react-router'
import type { Person } from '../types/person'
import { PersonStatusDialog } from './PersonStatusDialog'

interface PersonTableProps {
  items: Person[]
}

function isArchived(person: Person): boolean {
  // The backend omits `archivedAt` for active people, so treat a missing
  // value the same as `null` (the contract marks the field nullable, not required).
  return person.archivedAt != null
}

function genderLabel(gender: Person['gender']): string {
  if (gender === 'MALE') return 'Nam'
  if (gender === 'FEMALE') return 'Nữ'
  if (gender === 'OTHER') return 'Khác'
  return '—'
}

export function PersonTable({ items }: PersonTableProps) {
  return (
    <Table>
      <Table.ScrollContainer>
        <Table.Content aria-label="Danh sách cư dân">
          <Table.Header>
            <Table.Column isRowHeader>Họ tên</Table.Column>
            <Table.Column>CCCD</Table.Column>
            <Table.Column>Giới tính</Table.Column>
            <Table.Column>Điện thoại</Table.Column>
            <Table.Column>Email</Table.Column>
            <Table.Column>Trạng thái</Table.Column>
            <Table.Column>Thao tác</Table.Column>
          </Table.Header>
          <Table.Body>
            {items.map((person) => (
              <Table.Row key={person.id} id={person.id}>
                <Table.Cell>{person.fullName}</Table.Cell>
                <Table.Cell>{person.nationalId ?? '—'}</Table.Cell>
                <Table.Cell>{genderLabel(person.gender)}</Table.Cell>
                <Table.Cell>{person.phone ?? '—'}</Table.Cell>
                <Table.Cell>{person.email ?? '—'}</Table.Cell>
                <Table.Cell>
                  <Chip size="sm" variant="soft" color={isArchived(person) ? 'default' : 'success'}>
                    <Chip.Label>{isArchived(person) ? 'Đã lưu trữ' : 'Đang hoạt động'}</Chip.Label>
                  </Chip>
                </Table.Cell>
                <Table.Cell>
                  <div className="flex flex-wrap items-center gap-2">
                    <Link
                      to={`/people/${person.id}/edit`}
                      aria-label={`Sửa cư dân ${person.fullName}`}
                      className={buttonVariants({ variant: 'tertiary', size: 'sm' })}
                    >
                      Sửa
                    </Link>
                    <PersonStatusDialog
                      person={person}
                      action={isArchived(person) ? 'restore' : 'archive'}
                    />
                  </div>
                </Table.Cell>
              </Table.Row>
            ))}
          </Table.Body>
        </Table.Content>
      </Table.ScrollContainer>
    </Table>
  )
}
