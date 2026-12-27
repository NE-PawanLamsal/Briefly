package de.briefly.location;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** A finished search in the cache table locations.office_searches. "Not found" is stored too (found = false). */
@Entity
@Table(name = "office_searches")
public class OfficeSearch {

    /** The search words in lower case, separated by spaces. */
    @Id
    @Column(columnDefinition = "text")
    private String searchKey;

    @Column(nullable = false)
    private boolean found;

    @Column(nullable = false)
    private Instant searchedAt = Instant.now();

    @Column(columnDefinition = "text")
    private String name;

    @Column(columnDefinition = "text")
    private String address;

    private Double latitude;

    private Double longitude;

    @Column(columnDefinition = "text")
    private String openingHours;

    protected OfficeSearch() {
        // for JPA
    }

    private OfficeSearch(String searchKey) {
        this.searchKey = searchKey;
    }

    static OfficeSearch notFound(String searchKey) {
        return new OfficeSearch(searchKey);
    }

    static OfficeSearch found(String searchKey, Place office, String openingHours) {
        OfficeSearch search = new OfficeSearch(searchKey);
        search.found = true;
        search.name = office.name();
        search.address = office.address();
        search.latitude = office.latitude();
        search.longitude = office.longitude();
        search.openingHours = openingHours;
        return search;
    }

    public String getSearchKey() {
        return searchKey;
    }

    public boolean isFound() {
        return found;
    }

    public Instant getSearchedAt() {
        return searchedAt;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public String getOpeningHours() {
        return openingHours;
    }
}
