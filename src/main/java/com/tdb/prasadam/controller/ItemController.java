package com.tdb.prasadam.controller;

import com.tdb.prasadam.dto.request.ItemRequest;
import com.tdb.prasadam.dto.response.ItemResponse;
import com.tdb.prasadam.service.ItemService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/temples/{templeId}/items")
public class ItemController {

    private final ItemService service;

    public ItemController(ItemService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ItemResponse create(@PathVariable Long templeId, @Valid @RequestBody ItemRequest request) {
        return service.create(templeId, request);
    }

    @PutMapping("/{itemId}")
    ItemResponse update(@PathVariable Long templeId, @PathVariable Long itemId,
                        @Valid @RequestBody ItemRequest request) {
        return service.update(templeId, itemId, request);
    }

    @GetMapping
    List<ItemResponse> list(@PathVariable Long templeId) {
        return service.list(templeId);
    }

    @GetMapping("/{itemId}")
    ItemResponse get(@PathVariable Long templeId, @PathVariable Long itemId) {
        return service.get(templeId, itemId);
    }
}
