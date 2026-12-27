package de.briefly.deadline;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Request body of POST /api/deadlines. A date in the past is allowed: the app shows it as overdue. */
public record DeadlineRequest(
        @Schema(description = "Title of the calendar event", example = "Finanzamt Hildesheim: send documents")
        @NotBlank @Size(max = 200) String title,
        @Schema(example = "2027-01-14")
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "uuuu-MM-dd", lenient = OptBoolean.FALSE)
        @NotNull LocalDate date,
        @Schema(description = "Optional text of the event, for example what to do")
        @Size(max = 5_000) String description) {
}
