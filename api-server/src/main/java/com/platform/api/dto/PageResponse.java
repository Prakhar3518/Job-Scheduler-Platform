package com.platform.api.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * Uniform pagination envelope for every list endpoint in this API.
 * Deliberately NOT returning Spring Data's Page<T> directly from controllers:
 * Page's default JSON serialization exposes internal Pageable/Sort object
 * graphs that leak implementation detail and bloat the payload. This record
 * is the stable public contract the frontend's React Query hooks are built
 * against — Spring Data internals can change without breaking clients.
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean last
) {
    public static <T, R> PageResponse<R> from(Page<T> page, Function<T, R> mapper) {
        return new PageResponse<>(
                page.getContent().stream().map(mapper).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast()
        );
    }
}
