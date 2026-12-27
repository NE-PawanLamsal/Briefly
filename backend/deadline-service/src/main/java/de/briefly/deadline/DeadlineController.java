package de.briefly.deadline;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Public endpoints for deadlines, reached through the API Gateway. */
@RestController
@RequestMapping("/api/deadlines")
public class DeadlineController {

    private static final MediaType CALENDAR = new MediaType("text", "calendar", StandardCharsets.UTF_8);

    private final DeadlineRepository deadlines;
    private final IcsWriter icsWriter;

    public DeadlineController(DeadlineRepository deadlines, IcsWriter icsWriter) {
        this.deadlines = deadlines;
        this.icsWriter = icsWriter;
    }

    @Operation(summary = "Create a deadline")
    @ApiResponse(responseCode = "201", description = "The stored deadline with its id")
    @ApiResponse(responseCode = "400", description = "Title or date is missing or invalid", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DeadlineResponse create(@Valid @RequestBody DeadlineRequest request) {
        return DeadlineResponse.of(deadlines.save(
                new Deadline(request.title(), request.date(), request.description())));
    }

    @Operation(summary = "Download a deadline as a calendar file (.ics)")
    @ApiResponse(responseCode = "200", description = "The calendar file",
            content = @Content(mediaType = "text/calendar", schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "400", description = "The id is not a number", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "There is no deadline with this id", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{id}/ics")
    public ResponseEntity<byte[]> ics(@PathVariable long id) {
        Deadline deadline = deadlines.findById(id).orElseThrow(() -> new DeadlineNotFoundException(id));
        return ResponseEntity.ok().contentType(CALENDAR)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("deadline-" + id + ".ics").build().toString())
                .body(icsWriter.write(deadline));
    }
}
