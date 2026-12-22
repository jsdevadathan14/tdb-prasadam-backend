package com.tdb.prasadam.repository;

import com.tdb.prasadam.entity.PrasadamItem;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrasadamItemRepository extends JpaRepository<PrasadamItem, Long> {

    List<PrasadamItem> findByTempleIdOrderByNameAscIdAsc(Long templeId);

    Optional<PrasadamItem> findByIdAndTempleId(Long id, Long templeId);

    Optional<PrasadamItem> findByTempleIdAndNameIgnoreCase(Long templeId, String name);

    List<PrasadamItem> findByTempleIdAndIdIn(Long templeId, Collection<Long> ids);
}
