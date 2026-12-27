package de.briefly.location;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** "Never a wrong office": which search results are accepted and which are not. */
class OfficeMatcherTest {

    private static final Place FINANZAMT =
            place("office", "government", "Finanzamt Hildesheim", "Lüntzelstraße, Hildesheim", 52.1583, 9.9556);

    private final OfficeMatcher matcher = new OfficeMatcher();

    @Test
    void acceptsTheOffice() {
        assertThat(matcher.match("Finanzamt Hildesheim", List.of(FINANZAMT))).contains(FINANZAMT);
        assertThat(matcher.match("finanzamt  HILDESHEIM", List.of(FINANZAMT))).contains(FINANZAMT);
    }

    @Test
    void acceptsAnOfficeWithTheCityOnlyInTheAddress() {
        Place townHall = place("amenity", "townhall", "Bürgeramt Mitte", "Mathilde-Jacob-Platz, Berlin", 52.5, 13.3);
        assertThat(matcher.match("Bürgeramt Mitte Berlin", List.of(townHall))).contains(townHall);
    }

    @ParameterizedTest
    @CsvSource({
            "boundary, administrative, Hildesheim,           Stadt Hildesheim Hildesheim",   // real Nominatim answer
            "boundary, administrative, Hildesheim,           Hildesheim",
            "highway,  bus_stop,       Finanzamt Hildesheim, Finanzamt Hildesheim",
            "amenity,  parking,        Finanzamt Hildesheim, Finanzamt Hildesheim",
            "office,   government,     Finanzamt Alfeld,     Finanzamt Göttingen",           // other city
            "office,   government,     Zollamt Hildesheim,   Finanzamt Hildesheim",          // other kind of office
            "building, yes,            AOK,                  AOK Servicecenter Hildesheim"})  // not surely the same
    void rejectsEverythingElse(String category, String type, String name, String query) {
        Place place = place(category, type, name, "Hildesheim, Niedersachsen", 52.15, 9.95);
        assertThat(matcher.match(query, List.of(place))).isEmpty();
    }

    @Test
    void prefersTheExactName() {
        Place second = place("office", "government", "Finanzamt Hildesheim-Alfeld", "Kaiserstraße, Hildesheim", 52.1570, 9.9450);
        assertThat(matcher.match("Finanzamt Hildesheim", List.of(second, FINANZAMT))).contains(FINANZAMT);
    }

    @Test
    void doesNotGuessBetweenSeveralOffices() {
        Place one = place("office", "government", "Finanzamt Tiergarten", "Berlin", 52.53, 13.35);
        Place two = place("office", "government", "Finanzamt Spandau", "Berlin", 52.54, 13.20);
        assertThat(matcher.match("Finanzamt Berlin", List.of(one, two))).isEmpty();
    }

    @Test
    void treatsABuildingAndThePointInsideItAsOneOffice() {
        Place building = place("building", "yes", "Finanzamt Hildesheim", "Hildesheim", 52.1584, 9.9557);
        assertThat(matcher.match("Finanzamt Hildesheim", List.of(FINANZAMT, building))).contains(FINANZAMT);
    }

    private static Place place(String category, String type, String name, String address, double lat, double lon) {
        return new Place(category, type, name, name + ", " + address, address, lat, lon);
    }
}
