package de.briefly.deadline;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One deadline: one row in the table deadlines.deadlines. */
@Entity
@Table(name = "deadlines")
public class Deadline {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Stays the same for every download, so calendar apps can recognise the event when it is imported again. */
    @Column(nullable = false, unique = true)
    private UUID calendarUid = UUID.randomUUID();

    @Column(nullable = false, columnDefinition = "text")
    private String title;

    @Column(nullable = false)
    private LocalDate date;

    @Column(columnDefinition = "text")
    private String description;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Deadline() {
        // for JPA
    }

    public Deadline(String title, LocalDate date, String description) {
        this.title = title;
        this.date = date;
        this.description = description;
    }

    public Long getId() {
        return id;
    }

    public UUID getCalendarUid() {
        return calendarUid;
    }

    public String getTitle() {
        return title;
    }

    public LocalDate getDate() {
        return date;
    }

    public String getDescription() {
        return description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
