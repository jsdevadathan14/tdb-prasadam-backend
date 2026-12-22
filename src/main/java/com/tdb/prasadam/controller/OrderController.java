package com.tdb.prasadam.controller;

import com.tdb.prasadam.dto.request.OrderRequest;
import com.tdb.prasadam.dto.response.OrderResponse;
import com.tdb.prasadam.dto.response.PageResponse;
import com.tdb.prasadam.entity.OrderStatus;
import com.tdb.prasadam.service.OrderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping("/temples/{templeId}/orders")
    @ResponseStatus(HttpStatus.CREATED)
    OrderResponse place(@PathVariable Long templeId, @Valid @RequestBody OrderRequest request) {
        return service.place(templeId, request);
    }

    @GetMapping("/temples/{templeId}/orders")
    PageResponse<OrderResponse> search(
            @PathVariable Long templeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate collectionDate,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) String phone,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "must be at least 0")
            @Max(value = 1_000_000, message = "must be at most 1000000") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "must be at least 1")
            @Max(value = 100, message = "must be at most 100") int size) {
        return service.search(templeId, collectionDate, status, phone, page, size);
    }

    @GetMapping("/orders/{orderId}")
    OrderResponse get(@PathVariable Long orderId) {
        return service.get(orderId);
    }

    @PostMapping("/orders/{orderId}/cancel")
    OrderResponse cancel(@PathVariable Long orderId) {
        return service.cancel(orderId);
    }
}
