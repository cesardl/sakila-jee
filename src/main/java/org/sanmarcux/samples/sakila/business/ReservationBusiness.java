package org.sanmarcux.samples.sakila.business;

import org.sanmarcux.samples.sakila.dto.AvailabilityDTO;
import org.sanmarcux.samples.sakila.dto.RentalDTO;
import org.sanmarcux.samples.sakila.dto.ReservationDTO;
import org.sanmarcux.samples.sakila.dto.ReservationRequest;
import org.springframework.hateoas.EntityModel;

/**
 * From "is it in stock?" to "rented and paid". No transaction spans two calls: what connects
 * them is the reservation row, which expires on its own if the customer walks away.
 */
public interface ReservationBusiness {

    EntityModel<AvailabilityDTO> availability(Integer filmId, String username);

    /**
     * Idempotent while the reservation is active: the same customer asking again for the same
     * film gets the reservation they already have.
     */
    Saved<ReservationDTO> reserve(ReservationRequest request, String username);

    EntityModel<ReservationDTO> get(Integer reservationId);

    /**
     * Idempotent: a confirmed reservation answers with its rental and is not charged again.
     */
    Saved<RentalDTO> confirm(Integer reservationId, String username);
}
