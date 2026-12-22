package com.tdb.prasadam.dto.response;

import java.math.BigDecimal;

public record OrderLineResponse(Long itemId, String itemName, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
}
