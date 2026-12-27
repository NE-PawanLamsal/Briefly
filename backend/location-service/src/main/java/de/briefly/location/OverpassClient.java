package de.briefly.location;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

/** Reads the opening hours of an office. Many offices have none in OpenStreetMap. */
@Component
public class OverpassClient {

    private static final int SEARCH_RADIUS_METRES = 150;

    private final RestClient http;

    public OverpassClient(LocationProperties properties) {
        this.http = NominatimClient.restClient(
                properties.overpassUrl(), properties.userAgent(), properties.overpassTimeout());
    }

    /**
     * Looks around the office, because the hours are often on a point next to the building that Nominatim found.
     * Only a place with the same name counts, so the hours of a neighbour are never shown.
     */
    public Optional<String> openingHours(Place office) {
        String query = String.format(Locale.ROOT,
                "[out:json][timeout:5];nwr(around:%d,%.7f,%.7f)[\"opening_hours\"][\"name\"];out tags;",
                SEARCH_RADIUS_METRES, office.latitude(), office.longitude());
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("data", query);
        try {
            JsonNode answer = http.post().uri("/api/interpreter").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form).retrieve().body(JsonNode.class);
            if (answer == null || !answer.path("elements").isArray() || answer.has("remark")) {
                // Overpass reports a query that ran out of time as HTTP 200 with a "remark"
                throw new RestClientException("Overpass did not return a complete answer");
            }
            List<String> officeName = Words.of(office.name());
            return answer.path("elements").valueStream().map(element -> element.path("tags"))
                    .filter(tags -> Words.of(tags.path("name").asString("")).equals(officeName))
                    .map(tags -> tags.path("opening_hours").asString(""))
                    .filter(hours -> !hours.isBlank()).findFirst();
        } catch (RestClientException e) {
            throw OsmException.of(e);
        }
    }
}
