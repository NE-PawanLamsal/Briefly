package de.briefly.location;

/** One search result of Nominatim, reduced to the parts Briefly needs. */
record Place(String category, String type, String name, String displayName, String address,
        double latitude, double longitude) {
}
