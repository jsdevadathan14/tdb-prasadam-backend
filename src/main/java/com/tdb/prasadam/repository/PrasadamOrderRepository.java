package com.tdb.prasadam.repository;

import com.tdb.prasadam.dto.response.ItemCollectionResponse;
import com.tdb.prasadam.entity.PrasadamOrder;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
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

    /** Locks the order's row until the transaction ends, so only one of two simultaneous cancellations wins. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from PrasadamOrder o where o.id = :id")
    Optional<PrasadamOrder> findAndLock(@Param("id") Long id);

    /**
     * Quantity and amount per item for orders placed in [from, to), cancelled orders excluded. Amounts come
     * from the prices at order time; an item renamed during the day is still one row, under its current name.
     */
    @Query("""
            select new com.tdb.prasadam.dto.response.ItemCollectionResponse(
                item.id, item.name, sum(line.quantity), sum(line.lineTotal))
            from OrderLine line join line.item item
            where line.order.temple.id = :templeId
              and line.order.placedAt >= :from
              and line.order.placedAt < :to
              and line.order.status <> com.tdb.prasadam.entity.OrderStatus.CANCELLED
            group by item.id, item.name
            order by item.name, item.id""")
    List<ItemCollectionResponse> collectionPerItem(@Param("templeId") Long templeId, @Param("from") Instant from,
                                                   @Param("to") Instant to);
}
