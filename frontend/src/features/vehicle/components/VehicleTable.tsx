import { Chip, Table } from '@heroui/react'
import { formatDate } from '@/lib/format/date'
import { VEHICLE_STATUS_LABELS, VEHICLE_TYPE_LABELS } from '../format'
import type { Vehicle } from '../types/vehicle'
import { DeregisterVehicleDialog } from './DeregisterVehicleDialog'
import { EditVehicleDialog } from './EditVehicleDialog'

export function VehicleTable({ items }: { items: Vehicle[] }) {
  return (
    <Table>
      <Table.ScrollContainer>
        <Table.Content aria-label="Danh sách phương tiện">
          <Table.Header>
            <Table.Column isRowHeader>Biển số</Table.Column>
            <Table.Column>Loại xe</Table.Column>
            <Table.Column>Hộ / Căn hộ</Table.Column>
            <Table.Column>Đăng ký từ</Table.Column>
            <Table.Column>Đến</Table.Column>
            <Table.Column>Trạng thái</Table.Column>
            <Table.Column>Thao tác</Table.Column>
          </Table.Header>
          <Table.Body>
            {items.map((vehicle) => (
              <Table.Row key={vehicle.id} id={vehicle.id}>
                <Table.Cell>{vehicle.plateNumber}</Table.Cell>
                <Table.Cell>{VEHICLE_TYPE_LABELS[vehicle.vehicleType]}</Table.Cell>
                <Table.Cell>
                  {vehicle.registration.headName ?? 'Chưa rõ chủ hộ'}
                  <span className="text-default-500 block text-xs">
                    {vehicle.registration.apartmentCode ?? 'Chưa cư trú căn hộ'}
                  </span>
                </Table.Cell>
                <Table.Cell>{formatDate(vehicle.registration.startDate)}</Table.Cell>
                <Table.Cell>{formatDate(vehicle.registration.endDate)}</Table.Cell>
                <Table.Cell>
                  <Chip
                    size="sm"
                    variant="soft"
                    color={vehicle.status === 'ACTIVE' ? 'success' : 'default'}
                  >
                    <Chip.Label>{VEHICLE_STATUS_LABELS[vehicle.status]}</Chip.Label>
                  </Chip>
                </Table.Cell>
                <Table.Cell>
                  <div className="flex flex-wrap gap-2">
                    <EditVehicleDialog vehicle={vehicle} />
                    {vehicle.status === 'ACTIVE' ? (
                      <DeregisterVehicleDialog vehicle={vehicle} />
                    ) : null}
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
