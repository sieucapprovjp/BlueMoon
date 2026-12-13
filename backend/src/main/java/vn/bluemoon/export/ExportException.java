package vn.bluemoon.export;

import java.util.List;
import org.springframework.http.HttpStatus;
import vn.bluemoon.common.exception.ApiError;

public class ExportException extends RuntimeException {
  private final HttpStatus status;
  private final String code;
  private final String field;

  private ExportException(HttpStatus status, String code, String field, String message) {
    super(message);
    this.status = status;
    this.code = code;
    this.field = field;
  }

  public static ExportException invalid(String field, String message) {
    return new ExportException(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED", field, message);
  }

  public static ExportException tooLarge(int limit) {
    return new ExportException(HttpStatus.UNPROCESSABLE_ENTITY, "EXPORT_TOO_LARGE", null,
        "The export has more than " + limit + " rows. Narrow the filters and try again.");
  }

  public HttpStatus status() {
    return status;
  }

  public ApiError body() {
    List<ApiError.Detail> details = field == null ? List.of()
        : List.of(new ApiError.Detail(field, "INVALID_VALUE", getMessage()));
    return ApiError.of(code, getMessage(), details);
  }
}
