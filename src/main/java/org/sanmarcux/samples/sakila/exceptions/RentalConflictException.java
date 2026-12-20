package org.sanmarcux.samples.sakila.exceptions;

/**
 * The request is valid, but the current state of the copy, customer or reservation forbids it.
 */
public class RentalConflictException extends RuntimeException {

    public RentalConflictException(String message) {
        super(message);
    }
}
