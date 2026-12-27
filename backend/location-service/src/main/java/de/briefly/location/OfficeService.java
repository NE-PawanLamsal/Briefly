package de.briefly.location;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/** Finds an office: cache, then Nominatim (where is it?), then Overpass (when is it open?). */
@Service
public class OfficeService {

    private static final Logger log = LoggerFactory.getLogger(OfficeService.class);

    private final NominatimClient nominatim;
    private final OverpassClient overpass;
    private final OfficeMatcher matcher;
    private final OfficeSearchRepository cache;
    private final Duration cacheTime;

    public OfficeService(NominatimClient nominatim, OverpassClient overpass, OfficeMatcher matcher,
            OfficeSearchRepository cache, LocationProperties properties) {
        this.nominatim = nominatim;
        this.overpass = overpass;
        this.matcher = matcher;
        this.cache = cache;
        this.cacheTime = properties.cacheTime();
    }

    /** Returns empty if OpenStreetMap does not know the office or the name fits several places. */
    public Optional<OfficeResponse> find(String query, String city) {
        String fullQuery = withCity(query, city);
        String key = String.join(" ", Words.of(fullQuery));
        if (key.isEmpty()) {
            return Optional.empty();
        }
        return cached(key).orElseGet(() -> searchOnce(fullQuery, key));
    }

    /** One search at a time: a second request for the same office waits and then finds it in the cache. */
    private synchronized Optional<OfficeResponse> searchOnce(String query, String key) {
        return cached(key).orElseGet(() -> search(query, key));
    }

    private Optional<OfficeResponse> search(String query, String key) {
        Optional<Place> office = matcher.match(query, nominatim.search(query));
        if (office.isEmpty()) {
            cache.save(OfficeSearch.notFound(key));
            return Optional.empty();
        }
        String openingHours;
        try {
            openingHours = overpass.openingHours(office.get()).orElse(null);
        } catch (OsmException e) {
            // The address is still useful. Not cached, so the next search asks for the hours again.
            log.warn("Opening hours not available: {}", e.getMessage());
            return Optional.of(OfficeResponse.of(OfficeSearch.found(key, office.get(), null)));
        }
        return Optional.of(OfficeResponse.of(cache.save(OfficeSearch.found(key, office.get(), openingHours))));
    }

    /** Outer Optional: is there a fresh cache entry? Inner Optional: did that search find an office? */
    private Optional<Optional<OfficeResponse>> cached(String key) {
        return cache.findById(key)
                .filter(search -> search.getSearchedAt().isAfter(Instant.now().minus(cacheTime)))
                .map(search -> search.isFound() ? Optional.of(OfficeResponse.of(search)) : Optional.empty());
    }

    private static String withCity(String query, String city) {
        List<String> words = Words.of(query);
        return !StringUtils.hasText(city) || words.containsAll(Words.of(city)) ? query.strip()
                : query.strip() + " " + city.strip();
    }
}
