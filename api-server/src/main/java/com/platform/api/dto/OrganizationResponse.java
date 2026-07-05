package com.platform.api.dto;

import java.time.LocalDateTime;

public record OrganizationResponse(
        Long id,
        String name,
        String slug,
        Long ownerId,
        LocalDateTime createdAt
) {}
