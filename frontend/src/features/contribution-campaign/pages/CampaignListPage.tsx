import { Alert, Button, EmptyState, Skeleton, buttonVariants } from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { CampaignFiltersForm } from '../components/CampaignFiltersForm'
import { CampaignTable } from '../components/CampaignTable'
import { EMPTY_FILTERS, hasActiveFilters, toListQuery, type CampaignFilters } from '../filters'
import { useCampaignList } from '../queries/campaignQueries'

const PAGE_SIZE = 20

export function CampaignListPage() {
  const [draft, setDraft] = useState<CampaignFilters>(EMPTY_FILTERS)
  const [applied, setApplied] = useState<CampaignFilters>(EMPTY_FILTERS)
  const [page, setPage] = useState(0)

  const campaignsQuery = useCampaignList(toListQuery(applied, page, PAGE_SIZE))
  const apiError = campaignsQuery.error ? toApiError(campaignsQuery.error) : null
  const result = campaignsQuery.data
  const items = result?.items ?? []

  function applyFilters() {
    setApplied(draft)
    setPage(0)
  }

  function resetFilters() {
    setDraft(EMPTY_FILTERS)
    setApplied(EMPTY_FILTERS)
    setPage(0)
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Đợt ủng hộ</h1>
          <p className="text-default-500">
            Quỹ/đợt vận động tự nguyện, không tạo khoản nợ cho hộ dân.
          </p>
        </div>
        <Link to="/contribution-campaigns/new" className={buttonVariants({ variant: 'primary' })}>
          Tạo đợt ủng hộ
        </Link>
      </header>

      <CampaignFiltersForm
        value={draft}
        onChange={setDraft}
        onApply={applyFilters}
        onReset={resetFilters}
      />

      {campaignsQuery.isPending ? (
        <div className="flex flex-col gap-2" role="status" aria-label="Đang tải đợt ủng hộ">
          {Array.from({ length: 5 }, (_, index) => (
            <Skeleton key={index} className="h-10 w-full rounded-md" />
          ))}
        </div>
      ) : null}

      {apiError ? (
        <Alert status="danger">
          <Alert.Content>
            <Alert.Title>Không tải được danh sách đợt ủng hộ</Alert.Title>
            <Alert.Description>{apiError.message}</Alert.Description>
          </Alert.Content>
          <Button size="sm" variant="secondary" onPress={() => campaignsQuery.refetch()}>
            Thử lại
          </Button>
        </Alert>
      ) : null}

      {result && items.length === 0 ? (
        <EmptyState className="flex flex-col items-center gap-3 rounded-xl border border-default p-10 text-center">
          <h2 className="text-lg font-medium">Chưa có đợt ủng hộ nào</h2>
          <p className="text-default-500">
            {hasActiveFilters(applied)
              ? 'Không tìm thấy đợt ủng hộ phù hợp với bộ lọc hiện tại.'
              : 'Tạo đợt vận động đầu tiên rồi kích hoạt khi sẵn sàng nhận đóng góp.'}
          </p>
          {hasActiveFilters(applied) ? (
            <Button size="sm" variant="secondary" onPress={resetFilters}>
              Xóa lọc
            </Button>
          ) : (
            <Link
              to="/contribution-campaigns/new"
              className={buttonVariants({ variant: 'primary', size: 'sm' })}
            >
              Tạo đợt ủng hộ
            </Link>
          )}
        </EmptyState>
      ) : null}

      {result && items.length > 0 ? (
        <div className="flex flex-col gap-4">
          <CampaignTable items={items} />
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-default-500 text-sm">
              Trang {result.page + 1}/{Math.max(result.totalPages, 1)} · {result.totalElements} đợt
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
