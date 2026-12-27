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
import java.time.temporal.ChronoUnit;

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

    /** In microseconds, like PostgreSQL, so the first answer and every later one are the same. */
    @Column(nullable = false)
    private Instant createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Embedded
    private LetterAnalysis analysis;

    /** Null if the letter has no fixed date or the Deadline Service was not available. */
    @Embedded
    private SavedDeadline deadline;

    /** Null if no office was found or the Location Service was not available. */
    @Embedded
    private Office office;

    protected Document() {
        // for JPA
    }

    public Document(String text, LetterAnalysis analysis, SavedDeadline deadline, Office office) {
        this.text = text;
        this.analysis = analysis;
        this.deadline = deadline;
        this.office = office;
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

    public void setStatus(DocumentStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public LetterAnalysis getAnalysis() {
        return analysis;
    }

    public SavedDeadline getDeadline() {
        return deadline;
    }

    public Office getOffice() {
        return office;
    }
}
