package de.briefly.location;

import io.swagger.v3.oas.annotations.media.Schema;

/** The office as the app sees it. */
public record OfficeResponse(
        @Schema(example = "Finanzamt Hildesheim") String name,
        @Schema(example = "Lüntzelstraße 22, 31134 Hildesheim") String address,
        double latitude,
        double longitude,
        @Schema(description = "Opening hours in OpenStreetMap format, or null if they are not known",
                example = "Mo-Fr 08:00-12:00") String openingHours) {

    static OfficeResponse of(OfficeSearch search) {
        return new OfficeResponse(search.getName(), search.getAddress(), search.getLatitude(),
                search.getLongitude(), search.getOpeningHours());
    }
}
