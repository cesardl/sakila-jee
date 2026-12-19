package org.sanmarcux.samples.sakila.exceptions;

import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class UnknownSortPropertyAdvice {

    // Fixed text: the exception message names the entity class and echoes the raw parameter.
    @ExceptionHandler(PropertyReferenceException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String unknownSortPropertyHandler() {
        return "Unknown sort property";
    }
}
