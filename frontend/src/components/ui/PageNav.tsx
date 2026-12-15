import { Button } from '@heroui/react'

interface PageNavProps {
  page: number
  totalPages: number
  totalElements: number
  noun: string
  onPrevious: () => void
  onNext: () => void
}

/** Previous/next controls for the flat pagination shape of docs/architecture/api.md. */
export function PageNav({
  page,
  totalPages,
  totalElements,
  noun,
  onPrevious,
  onNext,
}: PageNavProps) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-3">
      <p className="text-default-500 text-sm">
        Trang {page + 1}/{Math.max(totalPages, 1)} · {totalElements} {noun}
      </p>
      <div className="flex flex-wrap gap-2">
        <Button size="sm" variant="secondary" isDisabled={page === 0} onPress={onPrevious}>
          Trước
        </Button>
        <Button size="sm" variant="secondary" isDisabled={page + 1 >= totalPages} onPress={onNext}>
          Sau
        </Button>
      </div>
    </div>
  )
}
