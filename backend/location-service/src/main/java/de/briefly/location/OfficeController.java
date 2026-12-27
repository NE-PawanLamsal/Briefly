package de.briefly.location;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Public endpoint for offices, reached through the API Gateway. */
@RestController
public class OfficeController {

    private final OfficeService service;

    public OfficeController(OfficeService service) {
        this.service = service;
    }

    @Operation(summary = "Find an office with address, coordinates and opening hours")
    @ApiResponse(responseCode = "200", description = "The office")
    @ApiResponse(responseCode = "400", description = "The query is missing or too long", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No matching office, or the name fits several places", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "429", description = "The OpenStreetMap limit is reached", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "502", description = "OpenStreetMap returned an unusable answer", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "OpenStreetMap is not available", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "504", description = "OpenStreetMap did not answer in time", content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping(path = "/api/offices", produces = MediaType.APPLICATION_JSON_VALUE)
    public OfficeResponse find(
            @Parameter(description = "German name of the office, with or without the city", example = "Finanzamt Hildesheim")
            @RequestParam @NotBlank @Size(max = 200) String query,
            @Parameter(description = "City, if it is not part of the query")
            @RequestParam(required = false) @Size(max = 100) String city) {
        return service.find(query, city).orElseThrow(OfficeNotFoundException::new);
    }
}
