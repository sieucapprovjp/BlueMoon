import {
  Alert,
  Button,
  EmptyState,
  Input,
  Label,
  ListBox,
  Select,
  Skeleton,
  TextField,
  buttonVariants,
} from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { ExportButton } from '@/components/ui/ExportButton'
import { HouseholdTable } from '../components/HouseholdTable'
import { useHouseholdList } from '../queries/householdQueries'
import type { HouseholdListQuery, HouseholdStatusFilter } from '../types/household'

const PAGE_SIZE = 20
const STATUS_OPTIONS: { id: HouseholdStatusFilter; label: string }[] = [
  { id: 'ALL', label: 'Tất cả' },
  { id: 'ACTIVE', label: 'Đang hoạt động' },
  { id: 'CLOSED', label: 'Đã đóng' },
]

export function HouseholdListPage() {
  const [q, setQ] = useState('')
  const [status, setStatus] = useState<HouseholdStatusFilter>('ALL')
  const [page, setPage] = useState(0)

  const query: HouseholdListQuery = {
    page,
    size: PAGE_SIZE,
    ...(q.trim() ? { q: q.trim() } : {}),
    ...(status !== 'ALL' ? { status } : {}),
  }
  const listQuery = useHouseholdList(query)
  const apiError = listQuery.error ? toApiError(listQuery.error) : null
  const result = listQuery.data
  const filtered = Boolean(q.trim()) || status !== 'ALL'

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Hộ gia đình</h1>
          <p className="text-default-500">
            Quản lý hộ, thành viên và chủ hộ; mở chi tiết hộ để mời cư dân tạo tài khoản.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <ExportButton
            label="Xuất danh sách cư dân (CSV)"
            path="/api/v1/households/export"
            filename="cu-dan.csv"
          />
          <Link to="/households/new" className={buttonVariants({ variant: 'primary' })}>
            Tạo hộ gia đình
          </Link>
        </div>
      </header>

      <div className="grid gap-4 rounded-xl border border-default p-4 sm:grid-cols-2">
        <TextField
          value={q}
          onChange={(value) => {
            setQ(value)
            setPage(0)
          }}
        >
          <Label>Tìm theo chủ hộ hoặc căn hộ</Label>
          <Input placeholder="Tên chủ hộ hoặc mã căn hộ" autoComplete="off" />
        </TextField>
        <Select
          selectedKey={status}
          onSelectionChange={(key) => {
            setStatus(String(key) as HouseholdStatusFilter)
            setPage(0)
          }}
        >
          <Label>Trạng thái</Label>
          <Select.Trigger>
            <Select.Value />
            <Select.Indicator />
          </Select.Trigger>
          <Select.Popover>
            <ListBox>
              {STATUS_OPTIONS.map((option) => (
                <ListBox.Item key={option.id} id={option.id} textValue={option.label}>
                  {option.label}
                </ListBox.Item>
              ))}
            </ListBox>
          </Select.Popover>
        </Select>
      </div>

      {listQuery.isPending ? (
        <div className="flex flex-col gap-2" role="status" aria-label="Đang tải hộ gia đình">
          {Array.from({ length: 5 }, (_, index) => (
            <Skeleton key={index} className="h-10 w-full rounded-md" />
          ))}
        </div>
      ) : null}

      {apiError ? (
        <Alert status="danger">
          <Alert.Content>
            <Alert.Title>Không tải được danh sách hộ gia đình</Alert.Title>
            <Alert.Description>{apiError.message}</Alert.Description>
          </Alert.Content>
          <Button size="sm" variant="secondary" onPress={() => listQuery.refetch()}>
            Thử lại
          </Button>
        </Alert>
      ) : null}

      {result && result.items.length === 0 ? (
        <EmptyState className="flex flex-col items-center gap-3 rounded-xl border border-default p-10 text-center">
          <h2 className="text-lg font-medium">Chưa có hộ gia đình nào</h2>
          <p className="text-default-500">
            {filtered
              ? 'Không tìm thấy hộ phù hợp với bộ lọc hiện tại.'
              : 'Bắt đầu bằng việc tạo hộ gia đình đầu tiên.'}
          </p>
        </EmptyState>
      ) : null}

      {result && result.items.length > 0 ? (
        <div className="flex flex-col gap-4">
          <HouseholdTable items={result.items} />
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-default-500 text-sm">
              Trang {result.page + 1}/{Math.max(result.totalPages, 1)} · {result.totalElements} hộ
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
