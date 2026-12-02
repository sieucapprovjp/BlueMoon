package vn.bluemoon.apartment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.springframework.data.domain.Page;
import vn.bluemoon.common.dto.PageMetadata;

@Schema(description = "Paginated list of apartments.")
public record ApartmentListResponse(

    @Schema(description = "Array of apartment resources.")
    List<ApartmentResponse> items,

    @Schema(description = "Pagination metadata.")
    PageMetadata page
) {

  public static ApartmentListResponse from(Page<ApartmentResponse> page) {
    return new ApartmentListResponse(page.getContent(), PageMetadata.from(page));
  }
}