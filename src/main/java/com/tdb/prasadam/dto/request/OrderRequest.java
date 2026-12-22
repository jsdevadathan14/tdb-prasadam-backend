package com.tdb.prasadam.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Carries no prices: the server computes the total. Phone format and date rules are checked in the service. */
public record OrderRequest(
        @NotBlank(message = "is required") @Size(max = 120, message = "must be at most 120 characters")
        String devoteeName,

        @NotBlank(message = "is required")
        String phone,

        @NotBlank(message = "is required") @Size(max = 80, message = "must be at most 80 characters")
        String collectionCounter,

        @NotNull(message = "is required")
        LocalDate collectionDate,

        @NotEmpty(message = "must contain at least one item") @Size(max = 50, message = "must contain at most 50 items")
        List<@NotNull(message = "must not be null") @Valid OrderItemRequest> items) {
}
