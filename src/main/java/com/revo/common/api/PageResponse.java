package com.revo.common.api;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }

    /** Maps entities to DTOs while converting, so entities never leave the service layer. */
    public static <E, T> PageResponse<T> from
    (
            Page<E> page,
            Function<? super E, ? extends T> mapper
    ) {
        return from(page.map(mapper));
    }
}
