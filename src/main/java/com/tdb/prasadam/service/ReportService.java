package com.tdb.prasadam.service;

import com.tdb.prasadam.dto.response.DailyCollectionResponse;
import com.tdb.prasadam.dto.response.ItemCollectionResponse;
import com.tdb.prasadam.exception.NotFoundException;
import com.tdb.prasadam.repository.PrasadamOrderRepository;
import com.tdb.prasadam.repository.TempleRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {

    private final TempleRepository temples;
    private final PrasadamOrderRepository orders;
    private final Clock clock;

    public ReportService(TempleRepository temples, PrasadamOrderRepository orders, Clock clock) {
        this.temples = temples;
        this.orders = orders;
        this.clock = clock;
    }

    /**
     * Money taken on one day: orders placed from 00:00 up to the next 00:00 in the business time zone (IST),
     * cancelled ones excluded. The total is added up from the item totals, so the two always agree.
     */
    @Transactional(readOnly = true)
    public DailyCollectionResponse dailyCollection(Long templeId, LocalDate date) {
        if (!temples.existsById(templeId)) {
            throw new NotFoundException("Temple " + templeId + " not found");
        }
        ZoneId businessZone = clock.getZone();
        Instant from = date.atStartOfDay(businessZone).toInstant();
        Instant to = date.plusDays(1).atStartOfDay(businessZone).toInstant();

        List<ItemCollectionResponse> items = orders.collectionPerItem(templeId, from, to);
        BigDecimal total = items.stream().map(ItemCollectionResponse::totalAmount)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        return new DailyCollectionResponse(templeId, date, total, items);
    }
}
