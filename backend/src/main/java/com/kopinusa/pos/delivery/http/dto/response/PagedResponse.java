package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.domain.model.PagedData;

import java.util.List;
import java.util.function.Function;

public record PagedResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    public static <S, T> PagedResponse<T> from(PagedData<S> source, Function<S, T> mapper) {
        return new PagedResponse<>(
                source.content().stream().map(mapper).toList(),
                source.page(),
                source.size(),
                source.totalElements(),
                source.totalPages()
        );
    }
}
