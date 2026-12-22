package com.tdb.prasadam.dto.response;

import java.util.List;

/** One page of a list. {@code page} is 0-based. */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
}
