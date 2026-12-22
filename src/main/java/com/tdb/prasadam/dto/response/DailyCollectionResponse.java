package com.tdb.prasadam.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DailyCollectionResponse(Long templeId, LocalDate date, BigDecimal totalAmount,
                                      List<ItemCollectionResponse> items) {
}
