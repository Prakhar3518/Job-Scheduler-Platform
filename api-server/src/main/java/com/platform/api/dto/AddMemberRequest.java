package com.platform.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import com.platform.common.enums.OrgRole;

public record AddMemberRequest(
        @NotBlank @Email String email,
        @NotNull OrgRole orgRole
) {}
