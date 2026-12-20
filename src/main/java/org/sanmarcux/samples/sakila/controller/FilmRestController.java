package org.sanmarcux.samples.sakila.controller;

import jakarta.validation.Valid;
import org.sanmarcux.samples.sakila.business.FilmBusiness;
import org.sanmarcux.samples.sakila.business.ReservationBusiness;
import org.sanmarcux.samples.sakila.dto.AvailabilityDTO;
import org.sanmarcux.samples.sakila.dto.FilmDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.SortDefault;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

/**
 * Created on 29/04/2018.
 *
 * @author Cesardl
 */
@RestController
@RequestMapping("/films")
public class FilmRestController {

    private static final Logger LOG = LoggerFactory.getLogger(FilmRestController.class);

    private FilmBusiness filmBusiness;
    private ReservationBusiness reservationBusiness;

    @Autowired
    public void setFilmBusiness(FilmBusiness filmBusiness) {
        this.filmBusiness = filmBusiness;
    }

    @Autowired
    public void setReservationBusiness(ReservationBusiness reservationBusiness) {
        this.reservationBusiness = reservationBusiness;
    }

    // The default sort is what makes paging safe: without an ORDER BY, MySQL may repeat or
    // skip rows between one page and the next.
    @GetMapping
    public PagedModel<EntityModel<FilmDTO>> listFilms(@RequestParam(defaultValue = "") final String title,
                                                  @SortDefault("filmId") final Pageable pageable) {
        LOG.info("Invoking Rest Service listFilms");

        return filmBusiness.list(title, pageable);
    }

    @PostMapping
    public ResponseEntity<EntityModel<FilmDTO>> createFilm(@Valid @RequestBody final FilmDTO payload) {
        LOG.info("Invoking Rest Service createFilm");

        EntityModel<FilmDTO> film = filmBusiness.create(payload);

        return ResponseEntity
                .created(film.getRequiredLink(IanaLinkRelations.SELF).toUri())
                .body(film);
    }

    @GetMapping("/{filmId}")
    public EntityModel<FilmDTO> getFilm(@PathVariable Integer filmId) {
        LOG.info("Invoking Rest Service getFilm");

        return filmBusiness.get(filmId);
    }

    @GetMapping("/{filmId}/availability")
    public EntityModel<AvailabilityDTO> getAvailability(@PathVariable Integer filmId, final Principal principal) {
        LOG.info("Invoking Rest Service getAvailability");

        return reservationBusiness.availability(filmId, principal.getName());
    }
}
