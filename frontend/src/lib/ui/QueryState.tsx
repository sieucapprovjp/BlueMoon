import { Alert, Button, Skeleton } from '@heroui/react'
import type { ApiError } from '@/lib/api/errors'

export function LoadingRows({ label }: { label: string }) {
  return (
    <div className="flex flex-col gap-2" role="status" aria-label={label}>
      {Array.from({ length: 5 }, (_, index) => (
        <Skeleton key={index} className="h-10 w-full rounded-md" />
      ))}
    </div>
  )
}

export function ErrorBanner({
  title,
  error,
  onRetry,
}: {
  title: string
  error: ApiError
  onRetry?: () => void
}) {
  return (
    <Alert status="danger">
      <Alert.Content>
        <Alert.Title>{title}</Alert.Title>
        <Alert.Description>{error.message}</Alert.Description>
      </Alert.Content>
      {onRetry ? (
        <Button size="sm" variant="secondary" onPress={onRetry}>
          Thử lại
        </Button>
      ) : null}
    </Alert>
  )
}
