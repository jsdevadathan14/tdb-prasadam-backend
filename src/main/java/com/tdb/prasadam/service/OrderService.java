package com.tdb.prasadam.service;

import com.tdb.prasadam.dto.request.OrderItemRequest;
import com.tdb.prasadam.dto.request.OrderRequest;
import com.tdb.prasadam.dto.response.OrderResponse;
import com.tdb.prasadam.dto.response.PageResponse;
import com.tdb.prasadam.entity.OrderLine;
import com.tdb.prasadam.entity.OrderStatus;
import com.tdb.prasadam.entity.PrasadamItem;
import com.tdb.prasadam.entity.PrasadamOrder;
import com.tdb.prasadam.entity.Temple;
import com.tdb.prasadam.exception.ConflictException;
import com.tdb.prasadam.exception.InvalidFieldException;
import com.tdb.prasadam.exception.NotFoundException;
import com.tdb.prasadam.mapper.OrderMapper;
import com.tdb.prasadam.repository.OrderSpecifications;
import com.tdb.prasadam.repository.PrasadamItemRepository;
import com.tdb.prasadam.repository.PrasadamOrderRepository;
import com.tdb.prasadam.repository.TempleRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final TempleRepository temples;
    private final PrasadamItemRepository items;
    private final PrasadamOrderRepository orders;
    private final OrderMapper mapper;
    private final Clock clock;

    public OrderService(TempleRepository temples, PrasadamItemRepository items, PrasadamOrderRepository orders,
                        OrderMapper mapper, Clock clock) {
        this.temples = temples;
        this.items = items;
        this.orders = orders;
        this.mapper = mapper;
        this.clock = clock;
    }

    /**
     * The item rows are locked before their daily totals are read, so simultaneous orders cannot both take the
     * last of an item. READ_COMMITTED makes the total include the order this one waited for.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderResponse place(Long templeId, OrderRequest request) {
        Temple temple = temples.findById(templeId)
                .orElseThrow(() -> new NotFoundException("Temple " + templeId + " not found"));
        String phone = PhoneNumbers.normalise(request.phone());
        rejectPastDate(request.collectionDate());
        Map<Long, PrasadamItem> itemsById = lockItems(templeId, distinctItemIds(request.items()));

        PrasadamOrder order = new PrasadamOrder(temple, request.devoteeName().trim(), phone,
                request.collectionCounter().trim(), request.collectionDate(), placedNow());
        for (OrderItemRequest line : request.items()) {
            PrasadamItem item = orderableItem(itemsById, line.itemId(), templeId);
            rejectOverDailyLimit(templeId, item, line.quantity(), request.collectionDate());
            order.addLine(new OrderLine(item, line.quantity()));
        }
        return mapper.toResponse(orders.save(order));
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long orderId) {
        return orders.findById(orderId).map(mapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " not found"));
    }

    /** The daily limit is freed by the status alone: cancelled orders are left out of the day's sum. */
    @Transactional
    public OrderResponse cancel(Long orderId) {
        PrasadamOrder order = orders.findAndLock(orderId)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " not found"));
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ConflictException("Order " + orderId + " is already cancelled");
        }
        order.cancel();
        return mapper.toResponse(order);
    }

    /** Ordered by id: new orders join at the end, so they never shift the pages already read. */
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> search(Long templeId, LocalDate collectionDate, OrderStatus status,
                                              String phone, int page, int size) {
        if (!temples.existsById(templeId)) {
            throw new NotFoundException("Temple " + templeId + " not found");
        }
        String normalisedPhone = phone == null ? null : PhoneNumbers.normalise(phone);
        Page<PrasadamOrder> found = orders.findAll(
                OrderSpecifications.search(templeId, collectionDate, status, normalisedPhone),
                PageRequest.of(page, size, OrderSpecifications.stableOrder(collectionDate, status, normalisedPhone)));
        return mapper.toPage(found);
    }

    /** Cut to the column's precision, so the database never rounds it (possibly into the next day). */
    private Instant placedNow() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }

    private void rejectPastDate(LocalDate collectionDate) {
        if (collectionDate.isBefore(LocalDate.now(clock))) {
            throw new InvalidFieldException("collectionDate", "must be today or later");
        }
    }

    /** Always locks in ascending id, so two orders sharing items cannot deadlock. */
    private Map<Long, PrasadamItem> lockItems(Long templeId, SortedSet<Long> itemIds) {
        Map<Long, PrasadamItem> locked = new HashMap<>();
        for (Long itemId : itemIds) {
            items.findAndLock(itemId, templeId).ifPresent(item -> locked.put(itemId, item));
        }
        return locked;
    }

    private void rejectOverDailyLimit(Long templeId, PrasadamItem item, int quantity, LocalDate collectionDate) {
        if (item.getDailyLimit() == null) {
            return;
        }
        long left = item.getDailyLimit() - orders.quantityOrdered(templeId, item.getId(), collectionDate);
        if (quantity > left) {
            throw new ConflictException("Item " + item.getId() + " (" + item.getName() + ") has " + Math.max(left, 0)
                    + " left for " + collectionDate + " (daily limit " + item.getDailyLimit() + ")");
        }
    }

    private static SortedSet<Long> distinctItemIds(List<OrderItemRequest> lines) {
        SortedSet<Long> ids = new TreeSet<>();
        for (int i = 0; i < lines.size(); i++) {
            Long itemId = lines.get(i).itemId();
            if (!ids.add(itemId)) {
                throw new InvalidFieldException("items[" + i + "].itemId",
                        "item " + itemId + " is listed more than once; use one entry with the full quantity");
            }
        }
        return ids;
    }

    private static PrasadamItem orderableItem(Map<Long, PrasadamItem> itemsById, Long itemId, Long templeId) {
        PrasadamItem item = itemsById.get(itemId);
        if (item == null) {
            throw new NotFoundException("Item " + itemId + " not found in temple " + templeId);
        }
        if (!item.isActive()) {
            throw new ConflictException("Item " + itemId + " (" + item.getName() + ") is not available for order");
        }
        return item;
    }
}
