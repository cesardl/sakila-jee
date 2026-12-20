package org.sanmarcux.samples.sakila.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class RentalConflictAdvice {

    // An advice instead of @ResponseStatus on the exception: the error page hides messages,
    // and here the reason is what the client has to show.
    @ExceptionHandler(RentalConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public String rentalConflictHandler(RentalConflictException ex) {
        return ex.getMessage();
    }
}
