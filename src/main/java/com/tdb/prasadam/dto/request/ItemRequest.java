package com.tdb.prasadam.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Creates an item, or replaces all of its fields. {@code active} is explicit so an update never flips it by
 * omission. {@code dailyLimit} is optional: without it the item has no limit.
 */
public record ItemRequest(
        @NotBlank(message = "is required") @Size(max = 120, message = "must be at most 120 characters")
        String name,

        @NotNull(message = "is required")
        @DecimalMin(value = "0.01", message = "must be at least 0.01")
        @Digits(integer = 6, fraction = 2, message = "must have at most 6 digits before and 2 after the decimal point")
        BigDecimal price,

        @NotNull(message = "is required")
        Boolean active,

        @Min(value = 1, message = "must be at least 1")
        @Max(value = 1_000_000, message = "must be at most 1000000")
        Integer dailyLimit) {
}
