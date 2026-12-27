package de.briefly.document;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** The responsible office as the Location Service found it. A copy is kept with the letter. */
@Embeddable
public record Office(
        @Column(name = "office_name", columnDefinition = "text") String name,
        @Column(name = "office_address", columnDefinition = "text") String address,
        @Column(name = "office_latitude") Double latitude,
        @Column(name = "office_longitude") Double longitude,
        @Schema(description = "OpenStreetMap format, or null if not known", example = "Mo-Fr 08:00-12:00")
        @Column(name = "office_opening_hours", columnDefinition = "text") String openingHours) {
}
