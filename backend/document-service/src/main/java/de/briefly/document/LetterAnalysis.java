package de.briefly.document;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * The analysis as the AI Analysis Service returns it (architecture.md 1.6), already validated there.
 * It is stored in the same table row as the letter and returned unchanged to the app.
 */
@Embeddable
public record LetterAnalysis(
        @Column(nullable = false, columnDefinition = "text") String sender,
        @Column(nullable = false) @Enumerated(EnumType.STRING) LetterType letterType,
        @Column(nullable = false, columnDefinition = "text") String summary,
        @Column(nullable = false, columnDefinition = "text") String requiredAction,
        LocalDate deadline,
        @Column(columnDefinition = "text") String deadlineText,
        @Column(precision = 11, scale = 2) BigDecimal amount,
        @Column(nullable = false, columnDefinition = "text[]") List<String> requiredDocuments,
        @Column(columnDefinition = "text") String officeSearchQuery,
        @Column(nullable = false) Double confidence) {
}
