package de.briefly.document;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Calls the Location Service. HTTP 404 means that there is no matching office. */
@FeignClient(name = "location-service", url = "${briefly.location-url}")
public interface LocationClient {

    /** The optional parameter "city" is not needed: officeSearchQuery already contains the city. */
    @GetMapping("/api/offices")
    Office find(@RequestParam("query") String query);
}
