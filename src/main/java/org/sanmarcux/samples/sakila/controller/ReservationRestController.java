package org.sanmarcux.samples.sakila.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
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

@Tag(name = "Reservations")
@RestController
@RequestMapping(ApiVersion.V1 + "/reservations")
public class ReservationRestController {

    private static final Logger LOG = LoggerFactory.getLogger(ReservationRestController.class);

    private final ReservationBusiness reservationBusiness;

    public ReservationRestController(ReservationBusiness reservationBusiness) {
        this.reservationBusiness = reservationBusiness;
    }

    @Operation(summary = "Hold a free copy for 10 minutes",
            description = "Store and staff come from the login. Sending it again returns the same reservation.")
    @ApiResponse(responseCode = "201", description = "Reserved")
    @ApiResponse(responseCode = "200", description = "Already held for this customer: the same reservation")
    @ApiResponse(responseCode = "404", description = "Unknown film or customer", content = @Content)
    @ApiResponse(responseCode = "409", description = "Out of stock, or the customer is inactive or has overdue DVDs", content = @Content)
    @PostMapping
    public ResponseEntity<EntityModel<ReservationDTO>> reserve(@Valid @RequestBody final ReservationRequest request,
                                                               final Principal principal) {
        LOG.info("Invoking Rest Service reserve");

        return respond(reservationBusiness.reserve(request, principal.getName()));
    }

    @Operation(summary = "Get a reservation")
    @ApiResponse(responseCode = "200", description = "The reservation")
    @ApiResponse(responseCode = "404", description = "Unknown reservation", content = @Content)
    @GetMapping("/{reservationId}")
    public EntityModel<ReservationDTO> getReservation(@PathVariable Integer reservationId) {
        LOG.info("Invoking Rest Service getReservation");

        return reservationBusiness.get(reservationId);
    }

    /**
     * PUT, not POST: a reservation has exactly one rental, so a retry finds it already there.
     */
    @Operation(summary = "Confirm: rent the copy and charge the film's price",
            description = "Sending it again returns the same rental and charges nothing more.")
    @ApiResponse(responseCode = "201", description = "Rented")
    @ApiResponse(responseCode = "200", description = "Already confirmed: the same rental")
    @ApiResponse(responseCode = "404", description = "Unknown reservation", content = @Content)
    @ApiResponse(responseCode = "409", description = "The reservation expired, or the customer may no longer rent", content = @Content)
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
