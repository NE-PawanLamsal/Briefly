package de.briefly.document;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request body of POST /api/documents. The limit is the same as in the AI Analysis Service. */
public record DocumentRequest(
        @Schema(description = "Text of one letter, usually from OCR")
        @NotBlank @Size(max = 20_000) String text) {
}
