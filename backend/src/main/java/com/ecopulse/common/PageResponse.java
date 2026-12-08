package com.ecopulse.common;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/** The paging envelope of docs/api-contract.md section 1: {items, page, size, totalItems, totalPages}. */
public record PageResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalItems,
        int totalPages) {

    public static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> toItem) {
        return new PageResponse<>(page.getContent().stream().map(toItem).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
