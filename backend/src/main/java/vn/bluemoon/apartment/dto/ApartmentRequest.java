package vn.bluemoon.apartment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

@Schema(description = "Request payload for creating or updating an apartment.")
public record ApartmentRequest(

    @NotBlank
    @Size(min = 1, max = 32)
    @Schema(description = "Unique apartment code (automatically uppercased by server).",
        example = "A101")
    String code,

    @NotNull
    @Min(1)
    @Max(30)
    @Schema(description = "Floor number (1-30).", example = "1")
    Short floor,

    @NotNull
    @DecimalMin(value = "0", inclusive = false)
    @Schema(description = "Apartment area in square meters (must be positive).",
        example = "75.5")
    BigDecimal areaSquareMeters
) {}