package com.tdb.prasadam.repository;

import com.tdb.prasadam.entity.PrasadamOrder;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PrasadamOrderRepository extends JpaRepository<PrasadamOrder, Long>,
        JpaSpecificationExecutor<PrasadamOrder> {

    /** How much of an item is ordered for a collection date, cancelled orders excluded. */
    @Query("""
            select coalesce(sum(line.quantity), 0) from OrderLine line
            where line.item.id = :itemId
              and line.order.temple.id = :templeId
              and line.order.collectionDate = :collectionDate
              and line.order.status <> com.tdb.prasadam.entity.OrderStatus.CANCELLED""")
    long quantityOrdered(@Param("templeId") Long templeId, @Param("itemId") Long itemId,
                         @Param("collectionDate") LocalDate collectionDate);
}
