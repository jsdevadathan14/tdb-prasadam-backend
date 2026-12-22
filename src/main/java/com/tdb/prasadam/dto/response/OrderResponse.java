package com.tdb.prasadam.dto.response;

import com.tdb.prasadam.entity.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record OrderResponse(
        Long id,
        Long templeId,
        String devoteeName,
        String phone,
        String collectionCounter,
        LocalDate collectionDate,
        OrderStatus status,
        BigDecimal totalAmount,
        Instant placedAt,
        Instant cancelledAt,
        List<OrderLineResponse> items) {
}
