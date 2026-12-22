package com.tdb.prasadam.mapper;

import com.tdb.prasadam.dto.response.OrderLineResponse;
import com.tdb.prasadam.dto.response.OrderResponse;
import com.tdb.prasadam.dto.response.PageResponse;
import com.tdb.prasadam.entity.OrderLine;
import com.tdb.prasadam.entity.PrasadamOrder;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

@Component
public class OrderMapper {

    public OrderResponse toResponse(PrasadamOrder order) {
        return new OrderResponse(order.getId(), order.getTemple().getId(), order.getDevoteeName(), order.getPhone(),
                order.getCollectionCounter(), order.getCollectionDate(), order.getStatus(), order.getTotalAmount(),
                order.getPlacedAt(), order.getCancelledAt(), order.getLines().stream().map(this::toLine).toList());
    }

    public PageResponse<OrderResponse> toPage(Page<PrasadamOrder> page) {
        return new PageResponse<>(page.map(this::toResponse).getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    private OrderLineResponse toLine(OrderLine line) {
        return new OrderLineResponse(line.getItem().getId(), line.getItemName(), line.getUnitPrice(),
                line.getQuantity(), line.getLineTotal());
    }
}
