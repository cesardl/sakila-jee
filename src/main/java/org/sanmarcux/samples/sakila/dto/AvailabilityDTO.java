package org.sanmarcux.samples.sakila.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * What a customer needs to know before reserving, for the store of the logged-in staff member.
 *
 * @param available copies that can be reserved right now; 0 is a normal answer, not an error
 * @param dueDate   when it would be due if rented today
 */
public record AvailabilityDTO(Integer filmId, String filmTitle, Integer storeId, int available,
                              BigDecimal rentalRate, int rentalDuration, LocalDate dueDate) {
}
