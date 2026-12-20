package org.sanmarcux.samples.sakila.business;

import org.sanmarcux.samples.sakila.controller.CustomerRestController;
import org.sanmarcux.samples.sakila.controller.FilmRestController;
import org.sanmarcux.samples.sakila.controller.RentalRestController;
import org.sanmarcux.samples.sakila.controller.ReservationRestController;
import org.sanmarcux.samples.sakila.dto.ReservationDTO;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@Component
public class ReservationModelAssembler implements RepresentationModelAssembler<ReservationDTO, EntityModel<ReservationDTO>> {

    private final Clock clock;

    public ReservationModelAssembler(Clock clock) {
        this.clock = clock;
    }

    @Override
    public EntityModel<ReservationDTO> toModel(ReservationDTO reservation) {
        EntityModel<ReservationDTO> model = EntityModel.of(reservation,
                linkTo(methodOn(ReservationRestController.class).getReservation(reservation.reservationId())).withSelfRel(),
                linkTo(methodOn(FilmRestController.class).getFilm(reservation.filmId())).withRel("film"),
                linkTo(methodOn(CustomerRestController.class).one(reservation.customerId())).withRel("customer"));

        if (reservation.rentalId() != null) {
            model.add(linkTo(methodOn(RentalRestController.class).getRental(reservation.rentalId())).withRel("rental"));
        } else if (reservation.expiresAt().isAfter(LocalDateTime.now(clock))) {
            model.add(linkTo(methodOn(ReservationRestController.class).getReservation(reservation.reservationId())).slash("rental").withRel("confirm"));
        }
        return model;
    }
}
