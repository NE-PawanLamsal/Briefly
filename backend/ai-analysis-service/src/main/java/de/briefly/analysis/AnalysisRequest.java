package de.briefly.analysis;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request body of POST /internal/analyse. The size limit keeps one request from using up the Gemini quota. */
public record AnalysisRequest(
        @Schema(description = "Text of one letter, usually from OCR")
        @NotBlank @Size(max = 20_000) String text) {
}
