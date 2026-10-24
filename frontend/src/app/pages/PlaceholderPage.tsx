import { useQuery } from '@tanstack/react-query'
import { Button, Chip } from '@heroui/react'
import { getHealth } from '@/lib/api/health'

// Temporary bootstrap page. It proves the wiring of HeroUI styling,
// Tailwind utilities, the Axios client, and TanStack Query against the
// only documented contract endpoint (GET /health). It is replaced by the
// first feature pages once contract-approved endpoints exist.
export function PlaceholderPage() {
  const { data, isError, isLoading } = useQuery({
    queryKey: ['health'],
    queryFn: getHealth,
  })

  const backendState = isLoading
    ? { text: 'Backend: đang kiểm tra…', color: 'default' as const }
    : isError
      ? { text: 'Backend: không truy cập được', color: 'danger' as const }
      : { text: `Backend: ${data?.status ?? 'unknown'}`, color: 'success' as const }

  return (
    <main className="flex flex-1 flex-col items-center justify-center gap-6 p-6">
      <h1 className="text-3xl font-semibold">BlueMoon</h1>
      <p className="text-gray-600">
        Frontend shell đã sẵn sàng — đang chờ các API feature được approve trong contract.
      </p>
      <Chip color={backendState.color}>
        {backendState.text}
      </Chip>
      <Button>HeroUI + Tailwind wired ✓</Button>
    </main>
  )
}
