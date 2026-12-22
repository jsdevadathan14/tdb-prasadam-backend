package com.tdb.prasadam.dto.response;

import java.math.BigDecimal;

/** One item's share of a day's collection: how many units were ordered and what they came to. */
public record ItemCollectionResponse(Long itemId, String itemName, long quantity, BigDecimal totalAmount) {
}
