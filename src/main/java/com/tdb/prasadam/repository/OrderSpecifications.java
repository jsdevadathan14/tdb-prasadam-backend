package com.tdb.prasadam.repository;

import com.tdb.prasadam.entity.OrderStatus;
import com.tdb.prasadam.entity.PrasadamOrder;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

/** Builds the order search from the filters that are present, so each query can use its own index. */
public final class OrderSpecifications {

    private OrderSpecifications() {
    }

    /** A null filter is left out. {@code phone} must already be normalised. */
    public static Specification<PrasadamOrder> search(Long templeId, LocalDate collectionDate, OrderStatus status,
                                                      String phone) {
        List<Specification<PrasadamOrder>> filters = new ArrayList<>();
        filters.add((order, query, cb) -> cb.equal(order.get("temple").get("id"), templeId));
        if (collectionDate != null) {
            filters.add((order, query, cb) -> cb.equal(order.get("collectionDate"), collectionDate));
        }
        if (status != null) {
            filters.add((order, query, cb) -> cb.equal(order.get("status"), status));
        }
        if (phone != null) {
            filters.add((order, query, cb) -> cb.equal(order.get("phone"), phone));
        }
        return Specification.allOf(filters);
    }

    /**
     * Ascending id. The filtered columns come first only to match the index: they hold one value in the
     * results, so they never change the order, but they let the database stop reading once a page is full.
     * A phone search matches only a few orders, so sorting those by id is enough.
     */
    public static Sort stableOrder(LocalDate collectionDate, OrderStatus status, String phone) {
        if (phone != null) {
            return Sort.by("id");
        }
        List<String> columns = new ArrayList<>(List.of("temple"));
        if (collectionDate != null) {
            columns.add("collectionDate");
        }
        if (status != null) {
            columns.add("status");
        }
        columns.add("id");
        return Sort.by(columns.toArray(String[]::new));
    }
}
