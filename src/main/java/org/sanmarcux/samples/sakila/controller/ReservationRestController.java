package org.sanmarcux.samples.sakila.controller;

import jakarta.validation.Valid;
import org.sanmarcux.samples.sakila.business.ReservationBusiness;
import org.sanmarcux.samples.sakila.business.Saved;
import org.sanmarcux.samples.sakila.dto.RentalDTO;
import org.sanmarcux.samples.sakila.dto.ReservationDTO;
import org.sanmarcux.samples.sakila.dto.ReservationRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/reservations")
public class ReservationRestController {

    private static final Logger LOG = LoggerFactory.getLogger(ReservationRestController.class);

    private final ReservationBusiness reservationBusiness;

    public ReservationRestController(ReservationBusiness reservationBusiness) {
        this.reservationBusiness = reservationBusiness;
    }

    @PostMapping
    public ResponseEntity<EntityModel<ReservationDTO>> reserve(@Valid @RequestBody final ReservationRequest request,
                                                               final Principal principal) {
        LOG.info("Invoking Rest Service reserve");

        return respond(reservationBusiness.reserve(request, principal.getName()));
    }

    @GetMapping("/{reservationId}")
    public EntityModel<ReservationDTO> getReservation(@PathVariable Integer reservationId) {
        LOG.info("Invoking Rest Service getReservation");

        return reservationBusiness.get(reservationId);
    }

    /**
     * PUT, not POST: a reservation has exactly one rental, so a retry finds it already there.
     */
    @PutMapping("/{reservationId}/rental")
    public ResponseEntity<EntityModel<RentalDTO>> confirmReservation(@PathVariable Integer reservationId,
                                                                     final Principal principal) {
        LOG.info("Invoking Rest Service confirmReservation");

        return respond(reservationBusiness.confirm(reservationId, principal.getName()));
    }

    private static <T> ResponseEntity<EntityModel<T>> respond(final Saved<T> saved) {
        return ResponseEntity.status(saved.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .location(saved.model().getRequiredLink(IanaLinkRelations.SELF).toUri())
                .body(saved.model());
    }
}
