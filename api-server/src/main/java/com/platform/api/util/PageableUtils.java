package com.platform.api.util;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;

/**
 * Every list controller in this codebase builds its Pageable through here,
 * never directly from raw query params. Two things matter:
 *
 * 1. Page size is capped at MAX_PAGE_SIZE regardless of what the client
 *    requests — an unbounded ?size= is a trivial DoS vector against a
 *    dashboard endpoint with no other rate limiting in front of it.
 * 2. Sort field is validated against an allowlist per resource type, not
 *    passed straight into Sort.by(). Spring Data will happily translate
 *    an arbitrary field name into a JPQL ORDER BY, so an unvalidated sort
 *    param is a minor information-disclosure/error-oracle risk (a client
 *    could probe entity field names via 400 errors) — cheap to close off.
 */
public final class PageableUtils {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private PageableUtils() {}

    public static Pageable build(int page, int size, String sortBy, String direction, Set<String> allowedSortFields, String defaultSortField) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);

        String field = (sortBy != null && allowedSortFields.contains(sortBy)) ? sortBy : defaultSortField;
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;

        return PageRequest.of(safePage, safeSize, Sort.by(dir, field));
    }

    public static Pageable buildDefault(int page, int size) {
        return build(page, size, null, "desc", Set.of(), "id");
    }
}
