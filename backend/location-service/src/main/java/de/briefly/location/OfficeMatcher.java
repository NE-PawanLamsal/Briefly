package de.briefly.location;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Decides whether a search result really is the office. When in doubt, "not found" is better than a wrong office. */
@Component
public class OfficeMatcher {

    private static final Set<String> OFFICE_AMENITIES = Set.of("townhall", "public_building");
    /** About 300 metres: a building and the point inside it are the same office. */
    private static final double SAME_PLACE_LATITUDE = 0.003;
    private static final double SAME_PLACE_LONGITUDE = 0.0045;

    public Optional<Place> match(String query, List<Place> places) {
        List<String> wanted = Words.of(query);
        List<Place> offices = places.stream().filter(OfficeMatcher::isOffice)
                .filter(place -> fits(place, wanted)).toList();
        List<Place> sameName = offices.stream().filter(place -> Words.of(place.name()).equals(wanted)).toList();
        List<Place> candidates = sameName.isEmpty() ? offices : sameName;
        // Several offices in different places, for example "Finanzamt Berlin": we cannot know which one is meant.
        return candidates.stream().findFirst()
                .filter(first -> candidates.stream().allMatch(other -> isSamePlace(first, other)));
    }

    /** Excludes cities, streets, bus stops and car parks with a similar name. */
    private static boolean isOffice(Place place) {
        return switch (place.category()) {
            case "office", "building" -> true;
            case "amenity" -> OFFICE_AMENITIES.contains(place.type());
            default -> false;
        };
    }

    /** The kind of office (first word) has to be in the name, the other words in the name or the address. */
    private static boolean fits(Place place, List<String> wanted) {
        Set<String> nameAndAddress = new HashSet<>(Words.of(place.name()));
        boolean rightKind = !wanted.isEmpty() && nameAndAddress.contains(wanted.getFirst());
        nameAndAddress.addAll(Words.of(place.displayName()));
        return rightKind && nameAndAddress.containsAll(wanted);
    }

    private static boolean isSamePlace(Place a, Place b) {
        return Math.abs(a.latitude() - b.latitude()) < SAME_PLACE_LATITUDE
                && Math.abs(a.longitude() - b.longitude()) < SAME_PLACE_LONGITUDE;
    }
}
