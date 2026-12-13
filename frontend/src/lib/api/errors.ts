import axios from 'axios'

// Shape documented in docs/architecture/error_handling.md and the `Error`
// schema in contracts/openapi.yaml. Details only ever carry safe,
// client-actionable text, so they can be shown next to a form field.
export interface ApiErrorDetail {
  code: string
  message: string
  field?: string
}

export interface ApiError {
  /** HTTP status, or `null` when the request never reached the server. */
  status: number | null
  code: string
  message: string
  details: ApiErrorDetail[]
  /** Safe field-level messages keyed by JSON property name. */
  fieldErrors: Record<string, string>
  requestId?: string
}

interface ApiErrorEnvelope {
  error?: {
    code?: string
    message?: string
    details?: ApiErrorDetail[]
    requestId?: string
  }
}

// Stable error codes are translated for the UI; message text is never used to
// infer behavior (docs/architecture/error_handling.md).
const CODE_MESSAGES: Record<string, string> = {
  VALIDATION_FAILED: 'Dữ liệu chưa hợp lệ. Vui lòng kiểm tra lại.',
  INVALID_VALUE: 'Giá trị không hợp lệ.',
  MALFORMED_REQUEST: 'Yêu cầu không hợp lệ.',
  RESOURCE_NOT_FOUND: 'Không tìm thấy dữ liệu yêu cầu.',
  TEMPORARY_RECORD_OVERLAP:
    'Cư dân đã có khai báo cùng loại chồng lấn thời gian này (khai báo liền kề được phép).',
  TEMPORARY_RECORD_STATE_CONFLICT: 'Khai báo không còn ở trạng thái đang hiệu lực.',
  FEE_RATE_OVERLAP: 'Khoảng thời gian bị trùng với mức phí đã cấu hình cho cùng loại phí.',
  FEE_RATE_ALREADY_CLOSED: 'Mức phí này đã được đóng.',
  CAMPAIGN_STATE_CONFLICT: 'Đợt ủng hộ không ở trạng thái cho phép thao tác này.',
  CAMPAIGN_HAS_CONTRIBUTIONS:
    'Đợt ủng hộ đã có phiếu đóng góp chưa hủy nên không thể hủy; hãy đóng đợt thay vì hủy.',
  UNAUTHENTICATED: 'Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.',
  ACCESS_DENIED: 'Bạn không có quyền thực hiện thao tác này.',
  DATA_CONFLICT: 'Dữ liệu bị trùng hoặc xung đột với dữ liệu hiện có.',
  INTERNAL_ERROR: 'Máy chủ gặp lỗi. Vui lòng thử lại sau.',
  NETWORK_ERROR: 'Không kết nối được tới máy chủ. Vui lòng thử lại.',
  UNKNOWN_ERROR: 'Đã xảy ra lỗi không mong muốn. Vui lòng thử lại.',
}

const DEFAULT_MESSAGE = 'Đã xảy ra lỗi không mong muốn. Vui lòng thử lại.'

function translate(code: string, fallback?: string): string {
  return CODE_MESSAGES[code] ?? fallback ?? DEFAULT_MESSAGE
}

function collectFieldErrors(details: ApiErrorDetail[]): Record<string, string> {
  const fieldErrors: Record<string, string> = {}
  for (const detail of details) {
    if (detail.field && !(detail.field in fieldErrors)) {
      fieldErrors[detail.field] = translate(detail.code, detail.message)
    }
  }
  return fieldErrors
}

/**
 * Normalizes anything thrown by the API boundary into one UI-friendly error.
 * Components branch on `code` and `status`, never on message text.
 */
export function toApiError(error: unknown): ApiError {
  if (axios.isAxiosError(error)) {
    const status = error.response?.status ?? null
    const envelope = (error.response?.data as ApiErrorEnvelope | undefined)?.error
    const code = envelope?.code ?? (status === null ? 'NETWORK_ERROR' : 'UNKNOWN_ERROR')
    const details = envelope?.details ?? []

    return {
      status,
      code,
      message: translate(code, envelope?.message),
      details,
      fieldErrors: collectFieldErrors(details),
      ...(envelope?.requestId ? { requestId: envelope.requestId } : {}),
    }
  }

  return {
    status: null,
    code: 'UNKNOWN_ERROR',
    message: DEFAULT_MESSAGE,
    details: [],
    fieldErrors: {},
  }
}

export function isNotFound(error: ApiError | null): boolean {
  return error?.status === 404
}
