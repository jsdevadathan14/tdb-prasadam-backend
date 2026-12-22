package com.tdb.prasadam.service;

import com.tdb.prasadam.dto.request.ItemRequest;
import com.tdb.prasadam.dto.response.ItemResponse;
import com.tdb.prasadam.entity.PrasadamItem;
import com.tdb.prasadam.entity.Temple;
import com.tdb.prasadam.exception.ConflictException;
import com.tdb.prasadam.exception.NotFoundException;
import com.tdb.prasadam.mapper.ItemMapper;
import com.tdb.prasadam.repository.PrasadamItemRepository;
import com.tdb.prasadam.repository.TempleRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ItemService {

    private final TempleRepository temples;
    private final PrasadamItemRepository items;
    private final ItemMapper mapper;

    public ItemService(TempleRepository temples, PrasadamItemRepository items, ItemMapper mapper) {
        this.temples = temples;
        this.items = items;
        this.mapper = mapper;
    }

    @Transactional
    public ItemResponse create(Long templeId, ItemRequest request) {
        Temple temple = requireTemple(templeId);
        String name = request.name().trim();
        rejectDuplicateName(templeId, name, null);
        PrasadamItem item = new PrasadamItem(temple, name, money(request.price()), request.active(),
                request.dailyLimit());
        return mapper.toResponse(items.save(item));
    }

    @Transactional
    public ItemResponse update(Long templeId, Long itemId, ItemRequest request) {
        requireTemple(templeId);
        PrasadamItem item = requireItem(templeId, itemId);
        String name = request.name().trim();
        rejectDuplicateName(templeId, name, itemId);
        item.update(name, money(request.price()), request.active(), request.dailyLimit());
        return mapper.toResponse(item);
    }

    @Transactional(readOnly = true)
    public List<ItemResponse> list(Long templeId) {
        requireTemple(templeId);
        return items.findByTempleIdOrderByNameAscIdAsc(templeId).stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ItemResponse get(Long templeId, Long itemId) {
        requireTemple(templeId);
        return mapper.toResponse(requireItem(templeId, itemId));
    }

    /** A clear message for the usual case; the UNIQUE constraint still decides a race between two requests. */
    private void rejectDuplicateName(Long templeId, String name, Long ownId) {
        items.findByTempleIdAndNameIgnoreCase(templeId, name)
                .filter(existing -> !existing.getId().equals(ownId))
                .ifPresent(existing -> {
                    throw new ConflictException("Temple " + templeId + " already has an item named " + existing.getName());
                });
    }

    private Temple requireTemple(Long templeId) {
        return temples.findById(templeId)
                .orElseThrow(() -> new NotFoundException("Temple " + templeId + " not found"));
    }

    private PrasadamItem requireItem(Long templeId, Long itemId) {
        return items.findByIdAndTempleId(itemId, templeId).orElseThrow(
                () -> new NotFoundException("Item " + itemId + " not found in temple " + templeId));
    }

    private static BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
