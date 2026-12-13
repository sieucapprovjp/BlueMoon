import { FieldError, Input, Label, TextField, Toast } from '@heroui/react'
import { useState } from 'react'
import { PersonPicker } from '@/features/temporary-record/components/PersonPicker'
import {
  useAddHouseholdMember,
  useCloseHousehold,
  useEndHouseholdMember,
  useTransferHouseholdHead,
} from '../queries/householdQueries'
import type { HouseholdMember } from '../types/household'
import { FormDialog } from './FormDialog'

function DateField({
  label,
  value,
  onChange,
}: {
  label: string
  value: string
  onChange: (value: string) => void
}) {
  return (
    <TextField value={value} onChange={onChange} type="date">
      <Label>{label}</Label>
      <Input />
      <FieldError />
    </TextField>
  )
}

export function AddMemberDialog({ householdId }: { householdId: string }) {
  const mutation = useAddHouseholdMember(householdId)
  const [personId, setPersonId] = useState('')
  const [startDate, setStartDate] = useState('')
  return (
    <FormDialog
      triggerLabel="Thêm thành viên"
      title="Thêm thành viên vào hộ"
      submitLabel="Thêm"
      onOpen={() => {
        setPersonId('')
        setStartDate('')
      }}
      onSubmit={async () => {
        if (!personId) return 'Vui lòng chọn cư dân.'
        if (!startDate) return 'Vui lòng chọn ngày bắt đầu.'
        await mutation.mutateAsync({ personId, startDate })
        Toast.toast.success('Đã thêm thành viên.')
      }}
    >
      <PersonPicker value={personId} onChange={setPersonId} activeOnly />
      <DateField label="Ngày bắt đầu" value={startDate} onChange={setStartDate} />
    </FormDialog>
  )
}

export function EndMemberDialog({
  householdId,
  member,
}: {
  householdId: string
  member: HouseholdMember
}) {
  const mutation = useEndHouseholdMember(householdId)
  const [endDate, setEndDate] = useState('')
  return (
    <FormDialog
      triggerLabel="Kết thúc"
      triggerAriaLabel={`Kết thúc tư cách thành viên của ${member.fullName}`}
      title={`Kết thúc tư cách thành viên của ${member.fullName}`}
      submitLabel="Xác nhận kết thúc"
      onOpen={() => setEndDate('')}
      onSubmit={async () => {
        if (!endDate) return 'Vui lòng chọn ngày kết thúc.'
        if (endDate <= member.startDate) return `Ngày kết thúc phải sau ${member.startDate}.`
        await mutation.mutateAsync({ memberId: member.id, endDate })
        Toast.toast.success('Đã kết thúc tư cách thành viên.')
      }}
    >
      <DateField label="Ngày kết thúc" value={endDate} onChange={setEndDate} />
    </FormDialog>
  )
}

export function TransferHeadDialog({ householdId }: { householdId: string }) {
  const mutation = useTransferHouseholdHead(householdId)
  const [personId, setPersonId] = useState('')
  const [effectiveDate, setEffectiveDate] = useState('')
  return (
    <FormDialog
      triggerLabel="Đổi chủ hộ"
      title="Chuyển chủ hộ"
      submitLabel="Xác nhận chuyển"
      onOpen={() => {
        setPersonId('')
        setEffectiveDate('')
      }}
      onSubmit={async () => {
        if (!personId) return 'Vui lòng chọn chủ hộ mới.'
        if (!effectiveDate) return 'Vui lòng chọn ngày hiệu lực.'
        await mutation.mutateAsync({ newHeadPersonId: personId, effectiveDate })
        Toast.toast.success('Đã chuyển chủ hộ.')
      }}
    >
      <PersonPicker label="Chủ hộ mới" value={personId} onChange={setPersonId} activeOnly />
      <DateField label="Ngày hiệu lực" value={effectiveDate} onChange={setEffectiveDate} />
    </FormDialog>
  )
}

export function CloseHouseholdDialog({ householdId }: { householdId: string }) {
  const mutation = useCloseHousehold(householdId)
  const [reason, setReason] = useState('')
  return (
    <FormDialog
      triggerLabel="Đóng hộ"
      variant="danger"
      title="Đóng hộ gia đình"
      submitLabel="Xác nhận đóng hộ"
      onOpen={() => setReason('')}
      onSubmit={async () => {
        if (!reason.trim()) return 'Vui lòng nhập lý do đóng hộ.'
        await mutation.mutateAsync(reason.trim())
        Toast.toast.success('Đã đóng hộ gia đình.')
      }}
    >
      <TextField value={reason} onChange={setReason}>
        <Label>Lý do đóng hộ</Label>
        <Input autoComplete="off" />
      </TextField>
    </FormDialog>
  )
}
