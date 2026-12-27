package de.briefly.location;

import java.net.http.HttpTimeoutException;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** An OpenStreetMap server did not give a usable answer. The message is safe to show to the caller. */
public class OsmException extends RuntimeException {

    private final HttpStatus status;

    private OsmException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    static OsmException of(RestClientException e) {
        if (e instanceof RestClientResponseException response) {
            if (response.getStatusCode().value() == 429) {
                return new OsmException(HttpStatus.TOO_MANY_REQUESTS,
                        "The office search limit is reached. Please try again later.", e);
            }
            if (response.getStatusCode().is5xxServerError()) {
                return unavailable(e);
            }
        } else if (e instanceof ResourceAccessException) {
            return e.getCause() instanceof HttpTimeoutException
                    ? new OsmException(HttpStatus.GATEWAY_TIMEOUT, "The office search took too long. Please try again.", e)
                    : unavailable(e);
        }
        return new OsmException(HttpStatus.BAD_GATEWAY, "The office search failed. Please try again.", e);
    }

    private static OsmException unavailable(Throwable cause) {
        return new OsmException(HttpStatus.SERVICE_UNAVAILABLE,
                "The office search is not available right now. Please try again later.", cause);
    }

    public HttpStatus status() {
        return status;
    }
}
