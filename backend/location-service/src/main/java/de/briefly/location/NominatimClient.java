package de.briefly.location;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

/**
 * Searches a place by name. Follows the Nominatim usage policy: a User-Agent that names the app and
 * at most one request per second.
 */
@Component
public class NominatimClient {

    private final RestClient http;
    private final Duration interval;
    private long nextRequestNanos = System.nanoTime();

    public NominatimClient(LocationProperties properties) {
        this.http = restClient(properties.nominatimUrl(), properties.userAgent(), properties.nominatimTimeout());
        this.interval = properties.nominatimInterval();
    }

    static RestClient restClient(String url, String userAgent, Duration timeout) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(timeout).build());
        factory.setReadTimeout(timeout);
        return RestClient.builder().baseUrl(url).requestFactory(factory)
                .defaultHeader(HttpHeaders.USER_AGENT, userAgent).build();
    }

    public List<Place> search(String query) {
        waitForTurn();
        try {
            JsonNode results = http.get()
                    .uri(uri -> uri.path("/search").queryParam("q", "{query}").queryParam("format", "jsonv2")
                            .queryParam("addressdetails", 1).queryParam("countrycodes", "de").queryParam("limit", 10)
                            .build(query))
                    .retrieve().body(JsonNode.class);
            if (results == null || !results.isArray()) {
                throw OsmException.of(new RestClientException("Nominatim did not return a list"));
            }
            List<Place> places = new ArrayList<>();
            results.forEach(result -> places.add(place(result)));
            return places;
        } catch (RestClientException e) {
            throw OsmException.of(e);
        }
    }

    /** Only one thread gets past this method at a time, and never sooner than the interval allows. */
    private synchronized void waitForTurn() {
        try {
            Thread.sleep(Duration.ofNanos(Math.max(0, nextRequestNanos - System.nanoTime())));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw OsmException.of(new RestClientException("Interrupted while waiting"));
        }
        nextRequestNanos = System.nanoTime() + interval.toNanos();
    }

    private static Place place(JsonNode result) {
        return new Place(text(result, "category"), text(result, "type"), text(result, "name"),
                text(result, "display_name"), address(result), result.path("lat").asDouble(0),
                result.path("lon").asDouble(0));
    }

    /** "Lüntzelstraße 22, 31134 Hildesheim", or the long form of Nominatim if there is no street. */
    private static String address(JsonNode result) {
        JsonNode parts = result.path("address");
        String city = Stream.of("city", "town", "village", "municipality")
                .map(key -> text(parts, key)).filter(value -> !value.isEmpty()).findFirst().orElse("");
        String street = text(parts, "road");
        if (street.isEmpty() || city.isEmpty()) {
            return text(result, "display_name");
        }
        return join(" ", street, text(parts, "house_number")) + ", " + join(" ", text(parts, "postcode"), city);
    }

    private static String join(String separator, String... values) {
        return Stream.of(values).filter(value -> !value.isEmpty()).collect(Collectors.joining(separator));
    }

    private static String text(JsonNode node, String key) {
        return node.path(key).asString("");
    }
}
