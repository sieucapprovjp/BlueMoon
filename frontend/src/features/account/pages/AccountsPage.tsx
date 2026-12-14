import { Alert, Button, Chip, EmptyState, Skeleton, Table, buttonVariants } from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { formatTimestamp } from '@/lib/format/date'
import {
  DisableDialog,
  IssueAccountDialog,
  ReplacementLinkDialog,
  RestoreDialog,
} from '../components/AccountDialogs'
import { useAccountList } from '../queries/accountQueries'

const PAGE_SIZE = 20
const STATUS_LABELS = {
  PENDING_ACTIVATION: 'Chờ kích hoạt',
  ACTIVE: 'Đang hoạt động',
  DISABLED: 'Đã vô hiệu hóa',
} as const
const STATUS_COLORS = {
  PENDING_ACTIVATION: 'warning',
  ACTIVE: 'success',
  DISABLED: 'default',
} as const

export function AccountsPage() {
  const [page, setPage] = useState(0)
  const query = useAccountList(page, PAGE_SIZE)
  const apiError = query.error ? toApiError(query.error) : null
  const result = query.data

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Tài khoản nhân viên</h1>
          <p className="text-default-500">
            Chỉ quản trị viên cấp, vô hiệu hóa và khôi phục tài khoản nhân viên.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Link to="/households" className={buttonVariants({ variant: 'secondary' })}>
            Mời cư dân từ hộ gia đình
          </Link>
          <IssueAccountDialog />
        </div>
      </header>

      {query.isPending ? (
        <div className="flex flex-col gap-2" role="status" aria-label="Đang tải tài khoản">
          {Array.from({ length: 5 }, (_, index) => (
            <Skeleton key={index} className="h-10 w-full rounded-md" />
          ))}
        </div>
      ) : null}

      {apiError ? (
        <Alert status="danger">
          <Alert.Content>
            <Alert.Title>Không tải được danh sách tài khoản</Alert.Title>
            <Alert.Description>{apiError.message}</Alert.Description>
          </Alert.Content>
          <Button size="sm" variant="secondary" onPress={() => query.refetch()}>
            Thử lại
          </Button>
        </Alert>
      ) : null}

      {result && result.items.length === 0 ? (
        <EmptyState className="rounded-xl border border-default p-10 text-center">
          <h2 className="text-lg font-medium">Chưa có tài khoản nào</h2>
        </EmptyState>
      ) : null}

      {result && result.items.length > 0 ? (
        <div className="flex flex-col gap-4">
          <Table>
            <Table.ScrollContainer>
              <Table.Content aria-label="Danh sách tài khoản">
                <Table.Header>
                  <Table.Column isRowHeader>Email</Table.Column>
                  <Table.Column>Họ tên</Table.Column>
                  <Table.Column>Vai trò</Table.Column>
                  <Table.Column>Trạng thái</Table.Column>
                  <Table.Column>Tạo lúc</Table.Column>
                  <Table.Column>Thao tác</Table.Column>
                </Table.Header>
                <Table.Body>
                  {result.items.map((account) => (
                    <Table.Row key={account.id} id={account.id}>
                      <Table.Cell>{account.email}</Table.Cell>
                      <Table.Cell>{account.fullName}</Table.Cell>
                      <Table.Cell>
                        {account.role === 'ACCOUNT_ADMIN' ? 'Quản trị viên' : 'Nhân viên'}
                      </Table.Cell>
                      <Table.Cell>
                        <Chip size="sm" variant="soft" color={STATUS_COLORS[account.status]}>
                          <Chip.Label>{STATUS_LABELS[account.status]}</Chip.Label>
                        </Chip>
                      </Table.Cell>
                      <Table.Cell>{formatTimestamp(account.createdAt)}</Table.Cell>
                      <Table.Cell>
                        <div className="flex flex-wrap gap-2">
                          {account.status === 'PENDING_ACTIVATION' ? (
                            <ReplacementLinkDialog account={account} />
                          ) : null}
                          {account.status === 'ACTIVE' && account.role === 'STAFF' ? (
                            <DisableDialog account={account} />
                          ) : null}
                          {account.status === 'DISABLED' ? (
                            <RestoreDialog account={account} />
                          ) : null}
                        </div>
                      </Table.Cell>
                    </Table.Row>
                  ))}
                </Table.Body>
              </Table.Content>
            </Table.ScrollContainer>
          </Table>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-default-500 text-sm">
              Trang {result.page + 1}/{Math.max(result.totalPages, 1)} · {result.totalElements} tài
              khoản
            </p>
            <div className="flex gap-2">
              <Button
                size="sm"
                variant="secondary"
                isDisabled={page === 0}
                onPress={() => setPage((current) => Math.max(current - 1, 0))}
              >
                Trước
              </Button>
              <Button
                size="sm"
                variant="secondary"
                isDisabled={page + 1 >= result.totalPages}
                onPress={() => setPage((current) => current + 1)}
              >
                Sau
              </Button>
            </div>
          </div>
        </div>
      ) : null}
    </div>
  )
}
