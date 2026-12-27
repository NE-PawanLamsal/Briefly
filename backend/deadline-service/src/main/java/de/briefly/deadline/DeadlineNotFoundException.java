package de.briefly.deadline;

/** There is no deadline with this id. */
public class DeadlineNotFoundException extends RuntimeException {

    public DeadlineNotFoundException(long id) {
        super("There is no deadline with the id " + id + ".");
    }
}
