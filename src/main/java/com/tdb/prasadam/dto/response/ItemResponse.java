package com.tdb.prasadam.dto.response;

import java.math.BigDecimal;

/** {@code dailyLimit} is null when the item has no limit. */
public record ItemResponse(Long id, Long templeId, String name, BigDecimal price, boolean active, Integer dailyLimit) {
}
