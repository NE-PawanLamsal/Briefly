package de.briefly.document;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** A stored letter as the app sees it: the combined result of all services. */
public record DocumentResponse(Long id, DocumentStatus status, Instant createdAt, String text, LetterAnalysis analysis,
        @Schema(description = "The saved deadline, or null if there is none") SavedDeadline deadline,
        @Schema(description = "The responsible office, or null if none was found") Office office) {

    static DocumentResponse of(Document document) {
        return new DocumentResponse(document.getId(), document.getStatus(), document.getCreatedAt(),
                document.getText(), document.getAnalysis(), document.getDeadline(), document.getOffice());
    }
}
