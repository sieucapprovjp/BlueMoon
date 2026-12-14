import { Chip, Table } from '@heroui/react'
import { formatDate } from '@/lib/format/date'
import { VEHICLE_STATUS_LABELS, VEHICLE_TYPE_LABELS } from '../format'
import type { Vehicle, VehicleRegistration } from '../types/vehicle'
import { DeregisterVehicleDialog } from './DeregisterVehicleDialog'
import { EditVehicleDialog } from './EditVehicleDialog'

/** The registration that decides the vehicle's current state: the one with the latest start. */
function currentRegistration(vehicle: Vehicle): VehicleRegistration | undefined {
  return vehicle.registrations[0]
}

export function VehicleTable({ items }: { items: Vehicle[] }) {
  return (
    <Table>
      <Table.ScrollContainer>
        <Table.Content aria-label="Danh sách phương tiện">
          <Table.Header>
            <Table.Column isRowHeader>Biển số</Table.Column>
            <Table.Column>Loại xe</Table.Column>
            <Table.Column>Căn hộ</Table.Column>
            <Table.Column>Đăng ký từ</Table.Column>
            <Table.Column>Đến</Table.Column>
            <Table.Column>Trạng thái</Table.Column>
            <Table.Column>Thao tác</Table.Column>
          </Table.Header>
          <Table.Body>
            {items.map((vehicle) => {
              const registration = currentRegistration(vehicle)
              const status = registration?.status ?? 'ENDED'
              return (
                <Table.Row key={vehicle.id} id={vehicle.id}>
                  <Table.Cell>{vehicle.plateNumber}</Table.Cell>
                  <Table.Cell>{VEHICLE_TYPE_LABELS[vehicle.vehicleType]}</Table.Cell>
                  <Table.Cell>{registration?.apartmentCode ?? '—'}</Table.Cell>
                  <Table.Cell>{formatDate(registration?.startDate)}</Table.Cell>
                  <Table.Cell>{formatDate(registration?.effectiveTo)}</Table.Cell>
                  <Table.Cell>
                    <Chip
                      size="sm"
                      variant="soft"
                      color={status === 'ACTIVE' ? 'success' : 'default'}
                    >
                      <Chip.Label>{VEHICLE_STATUS_LABELS[status]}</Chip.Label>
                    </Chip>
                  </Table.Cell>
                  <Table.Cell>
                    <div className="flex flex-wrap gap-2">
                      {registration && registration.effectiveTo === null ? (
                        <EditVehicleDialog vehicle={vehicle} />
                      ) : null}
                      {registration && registration.effectiveTo === null ? (
                        <DeregisterVehicleDialog vehicle={vehicle} />
                      ) : null}
                    </div>
                  </Table.Cell>
                </Table.Row>
              )
            })}
          </Table.Body>
        </Table.Content>
      </Table.ScrollContainer>
    </Table>
  )
}
