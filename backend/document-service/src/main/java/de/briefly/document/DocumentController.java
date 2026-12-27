package de.briefly.document;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Public endpoints for letters, reached through the API Gateway. */
@RestController
@RequestMapping(path = "/api/documents", produces = MediaType.APPLICATION_JSON_VALUE)
public class DocumentController {

    private final DocumentService service;

    public DocumentController(DocumentService service) {
        this.service = service;
    }

    @Operation(summary = "Submit a new letter: analyse it, save its deadline, find the office and store everything")
    @ApiResponse(responseCode = "201", description = "The stored letter")
    @ApiResponse(responseCode = "400", description = "The text is missing or too long", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "429", description = "The analysis limit is reached", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "502", description = "The letter could not be analysed", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "The analysis is not available", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "504", description = "The analysis took too long", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentResponse submit(@Valid @RequestBody DocumentRequest request) {
        return DocumentResponse.of(service.submit(request.text()));
    }

    @Operation(summary = "List all letters, the newest first")
    @GetMapping
    public List<DocumentResponse> list() {
        return service.list().stream().map(DocumentResponse::of).toList();
    }

    @Operation(summary = "Get one letter with its analysis, deadline and office")
    @ApiResponse(responseCode = "200", description = "The letter")
    @ApiResponse(responseCode = "400", description = "The id is not a number", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "There is no letter with this id", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{id}")
    public DocumentResponse get(@PathVariable long id) {
        return DocumentResponse.of(service.get(id));
    }

    @Operation(summary = "Mark a letter as open or done")
    @ApiResponse(responseCode = "200", description = "The changed letter")
    @ApiResponse(responseCode = "400", description = "The status is missing or not OPEN or DONE, or the id is not a number", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "There is no letter with this id", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @PatchMapping("/{id}/status")
    public DocumentResponse changeStatus(@PathVariable long id, @Valid @RequestBody StatusRequest request) {
        return DocumentResponse.of(service.changeStatus(id, request.status()));
    }
}
