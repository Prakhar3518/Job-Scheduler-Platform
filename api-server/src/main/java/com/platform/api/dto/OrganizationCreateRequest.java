package com.platform.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record OrganizationCreateRequest(
        @NotBlank @Size(max = 150) String name,

        // Slug validated at the DTO level (cheap, fails fast) AND re-derived/
        // checked for uniqueness at the service level (authoritative) — the
        // regex here is just to give the client an immediate 400 instead of
        // discovering a conflict only after a round trip.
        @NotBlank @Size(max = 150) @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$",
                message = "Slug must be lowercase alphanumeric with hyphens only")
        String slug
) {}
