package de.briefly.analysis;

import org.springframework.http.HttpStatus;

/** The analysis failed. The message is safe to show to the caller: no key, no letter text. */
public class AiException extends RuntimeException {

    private final HttpStatus status;

    public AiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
