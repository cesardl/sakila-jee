package org.sanmarcux.samples.sakila.dto;

import java.util.List;

/**
 * The titles of one actor's films in one category, both in alphabetical order.
 */
public record CategoryFilmsDTO(String category, List<String> titles) {
}
