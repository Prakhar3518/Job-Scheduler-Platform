package com.platform.api.dto;

import java.time.LocalDateTime;

public record MembershipResponse(
        Long id,
        Long userId,
        String userEmail,
        String userFullName,
        String orgRole,
        LocalDateTime joinedAt
) {}
