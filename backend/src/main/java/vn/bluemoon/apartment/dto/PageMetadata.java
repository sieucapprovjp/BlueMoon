package vn.bluemoon.apartment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.domain.Page;

@Schema(description = "Pagination metadata accompanying a page of results.")
public record PageMetadata(

    @Schema(description = "Zero-based page index.", minimum = "0")
    int page,

    @Schema(description = "Requested page size.", minimum = "1", maximum = "100")
    int size,

    @Schema(description = "Total number of matching elements.", minimum = "0")
    long totalElements,

    @Schema(description = "Total number of pages.", minimum = "0")
    int totalPages
) {

  public static <T> PageMetadata from(Page<T> page) {
    return new PageMetadata(
        page.getNumber(),
        page.getSize(),
        page.getTotalElements(),
        page.getTotalPages()
    );
  }
}