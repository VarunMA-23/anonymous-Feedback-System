package com.anonfeedback.common;

import java.util.List;

public record PageResponse<T>(
        int page,
        int size,
        long totalElements,
        int totalPages,
        List<T> items) {

    public PageResponse {
        items = List.copyOf(items);
    }
}
