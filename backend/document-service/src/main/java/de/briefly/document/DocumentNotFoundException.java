package de.briefly.document;

/** There is no letter with this id. */
public class DocumentNotFoundException extends RuntimeException {

    public DocumentNotFoundException(long id) {
        super("There is no letter with the id " + id + ".");
    }
}
