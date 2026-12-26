package de.briefly.document;

import org.springframework.http.HttpStatus;

/** The letter could not be analysed, so nothing was stored. The message is safe to show to the user. */
public class AnalysisFailedException extends RuntimeException {

    private final HttpStatus status;

    public AnalysisFailedException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
