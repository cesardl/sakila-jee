package org.sanmarcux.samples.sakila.dto;

import org.springframework.hateoas.server.core.Relation;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @param rentalId absent until the reservation is confirmed
 */
@Relation(collectionRelation = "reservations", itemRelation = "reservation")
public record ReservationDTO(Integer reservationId, Integer customerId, Integer filmId, String filmTitle,
                             Integer inventoryId, BigDecimal rentalRate, int rentalDuration,
                             LocalDateTime expiresAt, Integer rentalId) {
}
