import { Chip, Table, buttonVariants } from '@heroui/react'
import { Link } from 'react-router'
import type { Apartment } from '../types/apartment'
import { ApartmentStatusDialog } from './ApartmentStatusDialog'
import { OccupancyStatusChip } from './OccupancyStatusChip'

interface ApartmentTableProps {
  items: Apartment[]
}

function isRetired(apartment: Apartment): boolean {
  // The backend omits `retiredAt` for active apartments, so treat a missing
  // value the same as `null` (the contract marks the field nullable, not
  // required).
  return apartment.retiredAt != null
}

export function ApartmentTable({ items }: ApartmentTableProps) {
  return (
    <Table>
      <Table.ScrollContainer>
        <Table.Content aria-label="Danh sách căn hộ">
          <Table.Header>
            <Table.Column isRowHeader>Mã căn hộ</Table.Column>
            <Table.Column>Tầng</Table.Column>
            <Table.Column>Diện tích</Table.Column>
            <Table.Column>Trạng thái</Table.Column>
            <Table.Column>Cư trú</Table.Column>
            <Table.Column>Thao tác</Table.Column>
          </Table.Header>
          <Table.Body>
            {items.map((apartment) => (
              <Table.Row key={apartment.id} id={apartment.id}>
                <Table.Cell>
                  <Link to={`/apartments/${apartment.id}`} className="font-medium underline">
                    {apartment.code}
                  </Link>
                </Table.Cell>
                <Table.Cell>{apartment.floor}</Table.Cell>
                <Table.Cell>{apartment.areaSquareMeters} m²</Table.Cell>
                <Table.Cell>
                  <Chip
                    size="sm"
                    variant="soft"
                    color={isRetired(apartment) ? 'default' : 'success'}
                  >
                    <Chip.Label>{isRetired(apartment) ? 'Đã ngưng' : 'Đang sử dụng'}</Chip.Label>
                  </Chip>
                </Table.Cell>
                <Table.Cell>
                  <OccupancyStatusChip status={apartment.occupancyStatus} />
                </Table.Cell>
                <Table.Cell>
                  <div className="flex flex-wrap items-center gap-2">
                    <Link
                      to={`/apartments/${apartment.id}/edit`}
                      aria-label={`Sửa căn hộ ${apartment.code}`}
                      className={buttonVariants({ variant: 'tertiary', size: 'sm' })}
                    >
                      Sửa
                    </Link>
                    <ApartmentStatusDialog
                      apartment={apartment}
                      action={isRetired(apartment) ? 'restore' : 'retire'}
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
