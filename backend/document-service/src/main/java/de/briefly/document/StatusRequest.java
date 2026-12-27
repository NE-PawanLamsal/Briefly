package de.briefly.document;

import jakarta.validation.constraints.NotNull;

/** Request body of PATCH /api/documents/{id}/status. */
public record StatusRequest(@NotNull DocumentStatus status) {
}
