package com.platform.api.dto;

import java.time.LocalDateTime;

public record ProjectResponse(
        Long id,
        Long organizationId,
        String name,
        String slug,
        String description,
        Long createdById,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
