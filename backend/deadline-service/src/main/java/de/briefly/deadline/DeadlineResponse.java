package de.briefly.deadline;

import java.time.LocalDate;

/** A stored deadline. The id is needed to download the calendar file. */
public record DeadlineResponse(Long id, String title, LocalDate date, String description) {

    static DeadlineResponse of(Deadline deadline) {
        return new DeadlineResponse(deadline.getId(), deadline.getTitle(), deadline.getDate(), deadline.getDescription());
    }
}
