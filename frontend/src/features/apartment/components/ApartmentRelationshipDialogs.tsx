import {
  Alert,
  Button,
  FieldError,
  Form,
  Input,
  Label,
  ListBox,
  Modal,
  Select,
  TextField,
} from '@heroui/react'
import { useRef, useState, type FormEvent } from 'react'
import { useQuery } from '@tanstack/react-query'
import { toApiError } from '@/lib/api/errors'
import { findOwnerCandidates } from '../api/apartments'
import {
  useAssignInitialOwner,
  useEndOccupancy,
  useStartOccupancy,
  useTransferOwner,
} from '../queries/apartmentQueries'
import { isBusinessDate, isUuid } from '../relationships'
import type { Apartment, OccupancyType } from '../types/apartment'

interface OwnerTransferDialogProps {
  apartment: Apartment
  /** Start of the open ownership period. Omit it to enter the apartment's first owner instead. */
  openPeriodStart?: string
}

export function OwnerTransferDialog({ apartment, openPeriodStart }: OwnerTransferDialogProps) {
  const initial = openPeriodStart === undefined
  const [isOpen, setOpen] = useState(false)
  const [search, setSearch] = useState('')
  const [newOwnerId, setOwnerId] = useState('')
  const [effectiveDate, setDate] = useState('')
  const [changeNote, setNote] = useState('')
  const [validationError, setValidationError] = useState<string | null>(null)
  const pending = useRef(false)
  const transferOwner = useTransferOwner(apartment.id)
  const firstOwner = useAssignInitialOwner(apartment.id)
  const transfer = initial ? firstOwner : transferOwner
  const owners = useQuery({
    queryKey: ['apartment', 'owner-candidates', search],
    queryFn: () => findOwnerCandidates(search),
    enabled: isOpen,
  })
  const apiError = transfer.error ? toApiError(transfer.error) : null

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current) return
    if (!isUuid(newOwnerId) || !isBusinessDate(effectiveDate)) {
      setValidationError('Vui lòng chọn chủ sở hữu và nhập ngày hợp lệ.')
      return
    }
    if (!initial && effectiveDate <= openPeriodStart) {
      setValidationError('Ngày hiệu lực phải sau ngày bắt đầu kỳ sở hữu đang mở.')
      return
    }
    setValidationError(null)
    pending.current = true
    const note = changeNote.trim() ? { changeNote: changeNote.trim() } : {}
    const options = {
      onSuccess: () => setOpen(false),
      onSettled: () => {
        pending.current = false
      },
    }
    if (initial) {
      firstOwner.mutate({ ownerId: newOwnerId, startDate: effectiveDate, ...note }, options)
    } else {
      transferOwner.mutate({ newOwnerId, effectiveDate, ...note }, options)
    }
  }

  function onOpenChange(open: boolean) {
    if (pending.current) return
    if (open) {
      transfer.reset()
      setValidationError(null)
      setOwnerId('')
      setDate('')
      setNote('')
      setSearch('')
    }
    setOpen(open)
  }

  return (
    <Modal isOpen={isOpen} onOpenChange={onOpenChange}>
      <Button variant="primary">{initial ? 'Gán chủ sở hữu đầu tiên' : 'Chuyển nhượng'}</Button>
      <Modal.Backdrop isDismissable={!transfer.isPending}>
        <Modal.Container>
          <Modal.Dialog>
            <Modal.Header>
              <Modal.Heading>
                {initial ? 'Gán chủ sở hữu đầu tiên' : 'Chuyển nhượng'} căn hộ {apartment.code}
              </Modal.Heading>
            </Modal.Header>
            <Form onSubmit={handleSubmit} className="flex flex-col gap-4">
              <Modal.Body className="flex flex-col gap-4">
                <TextField
                  value={search}
                  onChange={(value) => {
                    setSearch(value)
                    setOwnerId('')
                  }}
                >
                  <Label>{initial ? 'Tìm chủ sở hữu' : 'Tìm chủ sở hữu mới'}</Label>
                  <Input placeholder="Nhập họ tên" />
                </TextField>
                <Select
                  selectedKey={newOwnerId || null}
                  onSelectionChange={(key) => setOwnerId(String(key ?? ''))}
                >
                  <Label>{initial ? 'Chủ sở hữu' : 'Chủ sở hữu mới'}</Label>
                  <Select.Trigger>
                    <Select.Value />
                    <Select.Indicator />
                  </Select.Trigger>
                  <Select.Popover>
                    <ListBox>
                      {(owners.data ?? []).map((owner) => (
                        <ListBox.Item
                          key={owner.id}
                          id={owner.id}
                          textValue={owner.fullName}
                          isDisabled={!owner.email || !owner.nationalId}
                        >
                          {owner.fullName}
                          {!owner.email || !owner.nationalId ? ' (thiếu email hoặc CCCD)' : ''}
                        </ListBox.Item>
                      ))}
                    </ListBox>
                  </Select.Popover>
                </Select>
                {owners.isPending ? <p role="status">Đang tải chủ sở hữu…</p> : null}
                {owners.error ? (
                  <Alert status="danger">
                    <Alert.Content>
                      <Alert.Description>Không tải được danh sách cư dân.</Alert.Description>
                    </Alert.Content>
                    <Button variant="secondary" onPress={() => owners.refetch()}>
                      Thử lại
                    </Button>
                  </Alert>
                ) : null}
                {owners.data?.length === 0 ? <p>Không tìm thấy cư dân phù hợp.</p> : null}
                <TextField
                  value={effectiveDate}
                  onChange={setDate}
                  isInvalid={Boolean(
                    apiError?.fieldErrors.effectiveDate ?? apiError?.fieldErrors.startDate,
                  )}
                >
                  <Label>{initial ? 'Ngày bắt đầu sở hữu' : 'Ngày hiệu lực'}</Label>
                  <Input type="date" />
                  <FieldError>
                    {apiError?.fieldErrors.effectiveDate ?? apiError?.fieldErrors.startDate}
                  </FieldError>
                </TextField>
                <TextField value={changeNote} onChange={setNote}>
                  <Label>{initial ? 'Ghi chú' : 'Ghi chú chuyển nhượng'}</Label>
                  <Input />
                </TextField>
                {validationError || apiError ? (
                  <Alert status="danger">
                    <Alert.Content>
                      <Alert.Description>{validationError ?? apiError?.message}</Alert.Description>
                    </Alert.Content>
                  </Alert>
                ) : null}
              </Modal.Body>
              <Modal.Footer>
                <Button
                  variant="secondary"
                  onPress={() => onOpenChange(false)}
                  isDisabled={transfer.isPending}
                >
                  Hủy
                </Button>
                <Button
                  type="submit"
                  variant="primary"
                  isDisabled={transfer.isPending || owners.isPending || Boolean(owners.error)}
                >
                  {transfer.isPending
                    ? 'Đang lưu…'
                    : initial
                      ? 'Xác nhận chủ sở hữu'
                      : 'Xác nhận chuyển nhượng'}
                </Button>
              </Modal.Footer>
            </Form>
          </Modal.Dialog>
        </Modal.Container>
      </Modal.Backdrop>
    </Modal>
  )
}

export function OccupancyDialog({
  apartment,
  action,
}: {
  apartment: Apartment
  action: 'start' | 'end'
}) {
  const [isOpen, setOpen] = useState(false)
  const [householdId, setHouseholdId] = useState('')
  const [occupancyType, setType] = useState<OccupancyType>('OWNER_OCCUPIED')
  const [date, setDate] = useState('')
  const [validationError, setValidationError] = useState<string | null>(null)
  const pending = useRef(false)
  const start = useStartOccupancy(apartment.id)
  const end = useEndOccupancy(apartment.id)
  const mutation = action === 'start' ? start : end
  const apiError = mutation.error ? toApiError(mutation.error) : null
  const title = action === 'start' ? 'Gán hộ gia đình' : 'Kết thúc cư trú'

  function onOpenChange(open: boolean) {
    if (pending.current) return
    if (open) {
      start.reset()
      end.reset()
      setDate('')
      setHouseholdId('')
      setType('OWNER_OCCUPIED')
      setValidationError(null)
    }
    setOpen(open)
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current) return
    if (!isBusinessDate(date)) {
      setValidationError('Vui lòng nhập ngày hợp lệ.')
      return
    }
    if (action === 'start' && !isUuid(householdId)) {
      setValidationError('Mã hộ gia đình phải là UUID hợp lệ.')
      return
    }
    if (
      action === 'end' &&
      (!apartment.currentHousehold || date <= apartment.currentHousehold.occupancyStartDate)
    ) {
      setValidationError('Ngày kết thúc phải sau ngày bắt đầu cư trú.')
      return
    }
    setValidationError(null)
    pending.current = true
    const options = {
      onSuccess: () => setOpen(false),
      onSettled: () => {
        pending.current = false
      },
    }
    if (action === 'start') {
      start.mutate({ householdId: householdId.trim(), occupancyType, startDate: date }, options)
    } else {
      end.mutate({ occupancyId: apartment.currentHousehold!.occupancyId, endDate: date }, options)
    }
  }

  return (
    <Modal isOpen={isOpen} onOpenChange={onOpenChange}>
      <Button variant="secondary">{title}</Button>
      <Modal.Backdrop isDismissable={!mutation.isPending}>
        <Modal.Container>
          <Modal.Dialog>
            <Modal.Header>
              <Modal.Heading>
                {title} tại căn hộ {apartment.code}
              </Modal.Heading>
            </Modal.Header>
            <Form onSubmit={handleSubmit} className="flex flex-col gap-4">
              <Modal.Body className="flex flex-col gap-4">
                {action === 'start' ? (
                  <>
                    <TextField
                      value={householdId}
                      onChange={setHouseholdId}
                      isInvalid={Boolean(apiError?.fieldErrors.householdId)}
                    >
                      <Label>Mã hộ gia đình (UUID)</Label>
                      <Input />
                      <FieldError>{apiError?.fieldErrors.householdId}</FieldError>
                    </TextField>
                    <Select
                      selectedKey={occupancyType}
                      onSelectionChange={(key) => setType(String(key) as OccupancyType)}
                    >
                      <Label>Hình thức cư trú</Label>
                      <Select.Trigger>
                        <Select.Value />
                        <Select.Indicator />
                      </Select.Trigger>
                      <Select.Popover>
                        <ListBox>
                          <ListBox.Item id="OWNER_OCCUPIED">Chủ sở hữu đang ở</ListBox.Item>
                          <ListBox.Item id="TENANT">Cho thuê</ListBox.Item>
                        </ListBox>
                      </Select.Popover>
                    </Select>
                  </>
                ) : (
                  <p>
                    Hộ gia đình {apartment.currentHousehold?.id} · bắt đầu{' '}
                    {apartment.currentHousehold?.occupancyStartDate}
                  </p>
                )}
                <TextField
                  value={date}
                  onChange={setDate}
                  isInvalid={Boolean(
                    apiError?.fieldErrors[action === 'start' ? 'startDate' : 'endDate'],
                  )}
                >
                  <Label>
                    {action === 'start' ? 'Ngày bắt đầu cư trú' : 'Ngày kết thúc cư trú'}
                  </Label>
                  <Input type="date" />
                  <FieldError>
                    {apiError?.fieldErrors[action === 'start' ? 'startDate' : 'endDate']}
                  </FieldError>
                </TextField>
                {action === 'end' ? (
                  <p className="text-default-500 text-sm">
                    Ngày kết thúc là ngày đầu tiên hộ gia đình không còn cư trú trong kỳ này.
                  </p>
                ) : null}
                {validationError || apiError ? (
                  <Alert status="danger">
                    <Alert.Content>
                      <Alert.Description>{validationError ?? apiError?.message}</Alert.Description>
                    </Alert.Content>
                  </Alert>
                ) : null}
              </Modal.Body>
              <Modal.Footer>
                <Button
                  variant="secondary"
                  onPress={() => onOpenChange(false)}
                  isDisabled={mutation.isPending}
                >
                  Hủy
                </Button>
                <Button type="submit" variant="primary" isDisabled={mutation.isPending}>
                  {mutation.isPending ? 'Đang lưu…' : 'Xác nhận'}
                </Button>
              </Modal.Footer>
            </Form>
          </Modal.Dialog>
        </Modal.Container>
      </Modal.Backdrop>
    </Modal>
  )
}
