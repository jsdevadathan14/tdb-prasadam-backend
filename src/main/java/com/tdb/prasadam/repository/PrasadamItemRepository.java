package com.tdb.prasadam.repository;

import com.tdb.prasadam.entity.PrasadamItem;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PrasadamItemRepository extends JpaRepository<PrasadamItem, Long> {

    List<PrasadamItem> findByTempleIdOrderByNameAscIdAsc(Long templeId);

    Optional<PrasadamItem> findByIdAndTempleId(Long id, Long templeId);

    Optional<PrasadamItem> findByTempleIdAndNameIgnoreCase(Long templeId, String name);

    /** Locks the item's row until the transaction ends, so orders for one item are checked one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from PrasadamItem i where i.id = :id and i.temple.id = :templeId")
    Optional<PrasadamItem> findAndLock(@Param("id") Long id, @Param("templeId") Long templeId);
}
