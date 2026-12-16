package com.kopinusa.pos.domain.model;

import java.util.List;

public record PagedData<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
