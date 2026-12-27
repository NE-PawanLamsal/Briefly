package de.briefly.document;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;

/** The deadline as the Deadline Service stored it. A copy is kept with the letter; the id opens the calendar file. */
@Embeddable
public record SavedDeadline(
        @Schema(description = "Id for GET /api/deadlines/{id}/ics")
        @Column(name = "saved_deadline_id") Long id,
        @Column(name = "saved_deadline_title", columnDefinition = "text") String title,
        @Column(name = "saved_deadline_date") LocalDate date) {
}
