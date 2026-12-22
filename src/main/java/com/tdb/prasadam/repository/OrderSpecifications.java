package com.tdb.prasadam.repository;

import com.tdb.prasadam.entity.OrderStatus;
import com.tdb.prasadam.entity.PrasadamOrder;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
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
}
