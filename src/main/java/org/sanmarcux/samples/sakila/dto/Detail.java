package org.sanmarcux.samples.sakila.dto;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.stream.Stream;

/**
 * The {@code detail} query parameter: how much of a resource to return. {@code full} only adds
 * fields to {@code simple}, so a client of one can read the other.
 */
public enum Detail {

    SIMPLE("simple"),
    FULL("full");

    private final String code;

    Detail(String code) {
        this.code = code;
    }

    // The value in the URL, and the one the API docs show.
    @JsonValue
    public String getCode() {
        return code;
    }

    public static Detail of(final String code) {
        return Stream.of(values())
                .filter(detail -> detail.code.equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("detail must be simple or full"));
    }
}
