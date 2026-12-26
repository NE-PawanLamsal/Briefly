package de.briefly.document;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** One letter with its analysis: one row in the table documents.documents. */
@Entity
@Table(name = "documents")
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "text")
    private String text;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private DocumentStatus status = DocumentStatus.OPEN;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Embedded
    private LetterAnalysis analysis;

    protected Document() {
        // for JPA
    }

    public Document(String text, LetterAnalysis analysis) {
        this.text = text;
        this.analysis = analysis;
    }

    public Long getId() {
        return id;
    }

    public String getText() {
        return text;
    }

    public DocumentStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public LetterAnalysis getAnalysis() {
        return analysis;
    }
}
