package de.briefly.location;

/** OpenStreetMap has no office that clearly fits the search. */
public class OfficeNotFoundException extends RuntimeException {

    public OfficeNotFoundException() {
        super("No matching office was found.");
    }
}
