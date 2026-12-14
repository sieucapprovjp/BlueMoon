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
  FEE_RATE_MISSING: 'Chưa cấu hình mức phí hiệu lực cho tháng này. Hãy thêm mức phí trước.',
  APARTMENT_WITHOUT_OWNER:
    'Có căn hộ chưa có chủ sở hữu vào ngày đầu tháng nên chưa thể chốt kỳ thu.',
  CHARGE_ALREADY_VOID: 'Khoản phí này đã bị hủy.',
  CHARGE_HAS_EFFECTIVE_ALLOCATION:
    'Khoản phí đã được thu bởi phiếu chưa hoàn tác; hãy hoàn tác phiếu trước khi hủy khoản phí.',
  CHARGE_NOT_PAYABLE: 'Khoản phí đã bị hủy nên không thể thu tiền.',
  ALLOCATION_EXCEEDS_OUTSTANDING:
    'Có khoản thu vượt quá số còn lại của khoản phí. Hãy tải lại và nhập lại số tiền.',
  ALLOCATION_TOTAL_MISMATCH: 'Tổng các dòng phân bổ không khớp với tổng phiếu thu.',
  RECEIPT_ALREADY_REVERSED: 'Phiếu này đã được hoàn tác trước đó.',
  CAMPAIGN_NOT_ACTIVE: 'Chỉ đợt ủng hộ đang diễn ra mới nhận đóng góp.',
  CONTRIBUTION_OUTSIDE_CAMPAIGN_PERIOD: 'Ngày nộp tiền nằm ngoài thời gian của đợt ủng hộ.',
  CONTRIBUTION_OUTSIDE_OCCUPANCY: 'Hộ gia đình không cư trú tại căn hộ nào vào ngày nộp tiền.',
  VEHICLE_ALREADY_REGISTERED:
    'Biển số này đã được đăng ký trong khoảng thời gian trùng với một đăng ký khác.',
  VEHICLE_TYPE_MISMATCH: 'Biển số đã thuộc một phương tiện khác loại. Hãy sửa phương tiện trước.',
  VEHICLE_TYPE_LOCKED: 'Phương tiện đã phát sinh phí gửi xe nên không thể đổi loại.',
  VEHICLE_REGISTRATION_ENDED: 'Phương tiện này không còn đăng ký đang hiệu lực.',
  VEHICLE_FEE_RATE_OVERLAP:
    'Khoảng thời gian bị trùng với mức phí gửi xe đã cấu hình cho cùng loại xe.',
  VEHICLE_FEE_RATE_ALREADY_CLOSED: 'Mức phí gửi xe này đã được đóng.',
  PARKING_RATE_MISSING:
    'Chưa cấu hình mức phí gửi xe hiệu lực cho loại xe đang có trong tháng này. Hãy thêm mức phí trước.',
  PARKING_CHARGE_DUPLICATE: 'Phương tiện này đã có phí gửi xe trong kỳ thu.',
  BILLING_CYCLE_NOT_CONFIRMED:
    'Hãy chốt kỳ thu phí bắt buộc của tháng này trước khi chốt phí gửi xe.',
  HOUSEHOLD_WITHOUT_OCCUPANCY:
    'Có phương tiện thuộc hộ không cư trú căn hộ nào vào ngày đầu tháng nên chưa thể chốt phí gửi xe.',
  VEHICLE_NOT_BILLABLE: 'Đăng ký phương tiện không còn bao trùm ngày đầu tháng của kỳ thu.',
  CHARGE_NOT_VOID: 'Chỉ khoản phí đã hủy mới được tạo lại.',
  CHARGE_ALREADY_REPLACED: 'Khoản phí đã hủy này đã có khoản thay thế.',
  UTILITY_NOTICE_DUPLICATE:
    'Căn hộ đã có thông báo hiệu lực cùng loại, tháng và nhà cung cấp. Hãy hủy thông báo cũ trước.',
  NOTICE_NOT_VOID: 'Chỉ thông báo đã hủy mới được thay thế.',
  NOTICE_ALREADY_REPLACED: 'Thông báo đã hủy này đã có thông báo thay thế.',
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
