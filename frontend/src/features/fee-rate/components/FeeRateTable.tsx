import {
  AlertDialog,
  Button,
  Chip,
  FieldError,
  Input,
  Label,
  Table,
  TextField,
  Toast,
  buttonVariants,
} from '@heroui/react'
import { useState } from 'react'
import { toApiError } from '@/lib/api/errors'
import { formatVnd } from '@/lib/format/currency'
import { formatMonth } from '@/lib/format/date'
import { FEE_CODE_LABELS } from '../format'
import { useCloseFeeRate } from '../queries/feeRateQueries'
import type { FeeRate } from '../types/feeRate'
import { validateCloseMonth } from '../validation'

interface FeeRateTableProps {
  items: FeeRate[]
}

export function FeeRateTable({ items }: FeeRateTableProps) {
  return (
    <Table>
      <Table.ScrollContainer>
        <Table.Content aria-label="Danh sách mức phí">
          <Table.Header>
            <Table.Column isRowHeader>Loại phí</Table.Column>
            <Table.Column>Đơn giá</Table.Column>
            <Table.Column>Từ tháng</Table.Column>
            <Table.Column>Đến tháng</Table.Column>
            <Table.Column>Thao tác</Table.Column>
          </Table.Header>
          <Table.Body>
            {items.map((rate) => (
              <Table.Row key={rate.id} id={rate.id}>
                <Table.Cell>
                  <Chip size="sm" variant="soft" color="default">
                    <Chip.Label>{FEE_CODE_LABELS[rate.feeCode]}</Chip.Label>
                  </Chip>
                </Table.Cell>
                <Table.Cell>{formatVnd(rate.rateVndPerSquareMeter)}</Table.Cell>
                <Table.Cell>{formatMonth(rate.effectiveFrom)}</Table.Cell>
                <Table.Cell>{formatMonth(rate.effectiveTo)}</Table.Cell>
                <Table.Cell>
                  {rate.effectiveTo ? (
                    <span className="text-default-500 text-sm">Đã đóng</span>
                  ) : (
                    <CloseFeeRateDialog rate={rate} />
                  )}
                </Table.Cell>
              </Table.Row>
            ))}
          </Table.Body>
        </Table.Content>
      </Table.ScrollContainer>
    </Table>
  )
}

function CloseFeeRateDialog({ rate }: { rate: FeeRate }) {
  const [effectiveTo, setEffectiveTo] = useState('')
  const close = useCloseFeeRate(rate.id)
  const error = effectiveTo ? validateCloseMonth(effectiveTo, rate.effectiveFrom) : undefined

  function handleConfirm() {
    close.mutate(
      { effectiveTo },
      {
        onSuccess: () => Toast.toast.success('Đã đóng mức phí.'),
        onError: (failure) => Toast.toast.danger(toApiError(failure).message),
      },
    )
  }

  return (
    <AlertDialog>
      <AlertDialog.Trigger
        aria-label={`Đóng mức phí ${FEE_CODE_LABELS[rate.feeCode]}`}
        className={buttonVariants({ variant: 'danger-soft', size: 'sm' })}
      >
        Đóng
      </AlertDialog.Trigger>
      <AlertDialog.Backdrop>
        <AlertDialog.Container>
          <AlertDialog.Dialog>
            <AlertDialog.Header>
              <AlertDialog.Icon status="warning" />
              <AlertDialog.Heading>Đóng mức phí này?</AlertDialog.Heading>
            </AlertDialog.Header>
            <AlertDialog.Body>
              <div className="flex flex-col gap-3">
                <p>
                  Mức phí {FEE_CODE_LABELS[rate.feeCode].toLowerCase()} sẽ không áp dụng từ tháng
                  kết thúc trở đi. Các khoản phí đã tạo vẫn giữ nguyên đơn giá đã chốt.
                </p>
                <TextField
                  value={effectiveTo}
                  onChange={setEffectiveTo}
                  type="date"
                  isInvalid={Boolean(error)}
                >
                  <Label>Tháng kết thúc (ngày đầu tháng)</Label>
                  <Input />
                  <FieldError>{error}</FieldError>
                </TextField>
              </div>
            </AlertDialog.Body>
            <AlertDialog.Footer>
              <Button slot="close" variant="secondary">
                Hủy
              </Button>
              <Button
                slot="close"
                variant="danger"
                isDisabled={Boolean(error) || close.isPending}
                onPress={handleConfirm}
              >
                Đóng mức phí
              </Button>
            </AlertDialog.Footer>
          </AlertDialog.Dialog>
        </AlertDialog.Container>
      </AlertDialog.Backdrop>
    </AlertDialog>
  )
}
