package com.tdb.prasadam.mapper;

import com.tdb.prasadam.dto.response.ItemResponse;
import com.tdb.prasadam.entity.PrasadamItem;
import org.springframework.stereotype.Component;

@Component
public class ItemMapper {

    public ItemResponse toResponse(PrasadamItem item) {
        return new ItemResponse(item.getId(), item.getTemple().getId(), item.getName(), item.getPrice(),
                item.isActive(), item.getDailyLimit());
    }
}
