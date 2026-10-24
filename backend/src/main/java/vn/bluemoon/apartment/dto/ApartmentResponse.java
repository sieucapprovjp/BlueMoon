package vn.bluemoon.apartment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import vn.bluemoon.apartment.entity.Apartment;

@Schema(description = "Apartment resource representation.")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApartmentResponse(

    @Schema(description = "Universally unique identifier (UUIDv7).")
    UUID id,

    @Schema(description = "Unique apartment code (uppercased).", example = "A101")
    String code,

    @Schema(description = "Floor number.", example = "1")
    short floor,

    @Schema(description = "Apartment area in square meters.", example = "75.5")
    BigDecimal areaSquareMeters,

    @Schema(description = "ISO 8601 timestamp in UTC.")
    Instant createdAt,

    @Schema(description = "ISO 8601 timestamp in UTC.")
    Instant updatedAt,

    @Schema(description = "Timestamp when the apartment was retired. Null if active.")
    Instant retiredAt
) {

  public static ApartmentResponse from(Apartment apartment) {
    return new ApartmentResponse(
        apartment.getId(),
        apartment.getCode(),
        apartment.getFloor(),
        apartment.getAreaSquareMeters(),
        apartment.getCreatedAt(),
        apartment.getUpdatedAt(),
        apartment.getRetiredAt()
    );
  }
}