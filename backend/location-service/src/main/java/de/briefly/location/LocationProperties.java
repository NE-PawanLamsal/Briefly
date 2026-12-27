package de.briefly.location;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/** Settings below briefly.location in application.yml. */
@ConfigurationProperties("briefly.location")
public record LocationProperties(String userAgent, String nominatimUrl, Duration nominatimTimeout,
        Duration nominatimInterval, String overpassUrl, Duration overpassTimeout, Duration cacheTime) {

    public LocationProperties {
        // Nominatim refuses requests that do not name the app, so there is always a User-Agent.
        userAgent = StringUtils.hasText(userAgent) ? userAgent : "Briefly/1.0 (student project)";
    }
}
