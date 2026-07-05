package com.platform.api.dto;

import java.util.List;

public record UserSummary(Long id, String email, String fullName, List<String> roles) {}
