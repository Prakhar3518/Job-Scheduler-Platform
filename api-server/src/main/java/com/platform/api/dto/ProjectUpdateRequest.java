package com.platform.api.dto;

import jakarta.validation.constraints.Size;

// Slug is intentionally NOT updatable — project slugs are used in URLs/
// worker configs; changing them after creation is a breaking change we
// choose not to support silently through a PATCH. A slug change would need
// to be a deliberate, explicit re-create-and-migrate operation instead.
public record ProjectUpdateRequest(
        @Size(max = 150) String name,
        @Size(max = 1000) String description
) {}
