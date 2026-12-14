import { AlertDialog, Button, Chip, Table, Toast, buttonVariants } from '@heroui/react'
import { Link } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { formatVnd } from '@/lib/format/currency'
import { formatDate } from '@/lib/format/date'
import { STATUS_COLORS, STATUS_LABELS } from '../format'
import {
  useActivateCampaign,
  useCancelCampaign,
  useCloseCampaign,
} from '../queries/campaignQueries'
import type { ContributionCampaign } from '../types/campaign'

interface CampaignTableProps {
  items: ContributionCampaign[]
}

export function CampaignTable({ items }: CampaignTableProps) {
  return (
    <Table>
      <Table.ScrollContainer>
        <Table.Content aria-label="Danh sách đợt ủng hộ">
          <Table.Header>
            <Table.Column isRowHeader>Tên đợt</Table.Column>
            <Table.Column>Thời gian</Table.Column>
            <Table.Column>Mục tiêu</Table.Column>
            <Table.Column>Gợi ý</Table.Column>
            <Table.Column>Trạng thái</Table.Column>
            <Table.Column>Thao tác</Table.Column>
          </Table.Header>
          <Table.Body>
            {items.map((campaign) => (
              <Table.Row key={campaign.id} id={campaign.id}>
                <Table.Cell>{campaign.name}</Table.Cell>
                <Table.Cell>
                  {formatDate(campaign.startDate)} – {formatDate(campaign.endDate)}
                </Table.Cell>
                <Table.Cell>{formatVnd(campaign.targetAmount)}</Table.Cell>
                <Table.Cell>{formatVnd(campaign.suggestedAmount)}</Table.Cell>
                <Table.Cell>
                  <Chip size="sm" variant="soft" color={STATUS_COLORS[campaign.status]}>
                    <Chip.Label>{STATUS_LABELS[campaign.status]}</Chip.Label>
                  </Chip>
                </Table.Cell>
                <Table.Cell>
                  <div className="flex flex-wrap items-center gap-2">
                    {campaign.status === 'DRAFT' ? (
                      <Link
                        to={`/contribution-campaigns/${campaign.id}/edit`}
                        className={buttonVariants({ variant: 'secondary', size: 'sm' })}
                      >
                        Sửa
                      </Link>
                    ) : null}
                    {campaign.status === 'DRAFT' ? (
                      <CampaignActionDialog campaign={campaign} action="activate" />
                    ) : null}
                    {campaign.status === 'ACTIVE' ? (
                      <CampaignActionDialog campaign={campaign} action="close" />
                    ) : null}
                    {campaign.status === 'DRAFT' || campaign.status === 'ACTIVE' ? (
                      <CampaignActionDialog campaign={campaign} action="cancel" />
                    ) : null}
                    {campaign.status === 'CLOSED' || campaign.status === 'CANCELLED' ? (
                      <span className="text-default-500 text-sm">Không còn thao tác</span>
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

type CampaignAction = 'activate' | 'close' | 'cancel'

const COPY: Record<
  CampaignAction,
  {
    trigger: string
    triggerVariant: 'secondary' | 'danger-soft'
    ariaLabel: (name: string) => string
    heading: (name: string) => string
    body: string
    confirm: string
    confirmVariant: 'primary' | 'danger'
    success: string
  }
> = {
  activate: {
    trigger: 'Kích hoạt',
    triggerVariant: 'secondary',
    ariaLabel: (name) => `Kích hoạt đợt ${name}`,
    heading: (name) => `Kích hoạt đợt "${name}"?`,
    body: 'Đợt ủng hộ chuyển sang trạng thái đang diễn ra và có thể ghi nhận đóng góp trong thời gian đã đặt.',
    confirm: 'Kích hoạt',
    confirmVariant: 'primary',
    success: 'Đã kích hoạt đợt ủng hộ.',
  },
  close: {
    trigger: 'Đóng đợt',
    triggerVariant: 'secondary',
    ariaLabel: (name) => `Đóng đợt ${name}`,
    heading: (name) => `Đóng đợt "${name}"?`,
    body: 'Đợt ủng hộ sẽ ngừng nhận đóng góp mới. Các phiếu đã ghi nhận vẫn được giữ nguyên.',
    confirm: 'Đóng đợt',
    confirmVariant: 'primary',
    success: 'Đã đóng đợt ủng hộ.',
  },
  cancel: {
    trigger: 'Hủy',
    triggerVariant: 'danger-soft',
    ariaLabel: (name) => `Hủy đợt ${name}`,
    heading: (name) => `Hủy đợt "${name}"?`,
    body: 'Đợt ủng hộ sẽ bị hủy và không thể mở lại. Đợt đã có phiếu đóng góp chưa hủy sẽ không thể hủy.',
    confirm: 'Hủy đợt',
    confirmVariant: 'danger',
    success: 'Đã hủy đợt ủng hộ.',
  },
}

function CampaignActionDialog({
  campaign,
  action,
}: {
  campaign: ContributionCampaign
  action: CampaignAction
}) {
  const activate = useActivateCampaign()
  const close = useCloseCampaign()
  const cancel = useCancelCampaign()
  const copy = COPY[action]
  const mutation = action === 'activate' ? activate : action === 'close' ? close : cancel

  function handleConfirm() {
    mutation.mutate(campaign.id, {
      onSuccess: () => Toast.toast.success(copy.success),
      onError: (failure) => Toast.toast.danger(toApiError(failure).message),
    })
  }

  return (
    <AlertDialog>
      <AlertDialog.Trigger
        aria-label={copy.ariaLabel(campaign.name)}
        className={buttonVariants({ variant: copy.triggerVariant, size: 'sm' })}
      >
        {copy.trigger}
      </AlertDialog.Trigger>
      <AlertDialog.Backdrop>
        <AlertDialog.Container>
          <AlertDialog.Dialog>
            <AlertDialog.Header>
              <AlertDialog.Icon status={action === 'cancel' ? 'danger' : 'warning'} />
              <AlertDialog.Heading>{copy.heading(campaign.name)}</AlertDialog.Heading>
            </AlertDialog.Header>
            <AlertDialog.Body>{copy.body}</AlertDialog.Body>
            <AlertDialog.Footer>
              <Button slot="close" variant="secondary">
                Không
              </Button>
              <Button
                slot="close"
                variant={copy.confirmVariant}
                isDisabled={mutation.isPending}
                onPress={handleConfirm}
              >
                {copy.confirm}
              </Button>
            </AlertDialog.Footer>
          </AlertDialog.Dialog>
        </AlertDialog.Container>
      </AlertDialog.Backdrop>
    </AlertDialog>
  )
}
