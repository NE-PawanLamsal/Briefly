package de.briefly.document;

import java.time.Instant;

/** A stored letter as the app sees it. */
public record DocumentResponse(Long id, DocumentStatus status, Instant createdAt, String text, LetterAnalysis analysis) {

    static DocumentResponse of(Document document) {
        return new DocumentResponse(document.getId(), document.getStatus(), document.getCreatedAt(),
                document.getText(), document.getAnalysis());
    }
}
