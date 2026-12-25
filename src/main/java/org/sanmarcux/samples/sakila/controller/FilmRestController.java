package org.sanmarcux.samples.sakila.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.sanmarcux.samples.sakila.business.FilmBusiness;
import org.sanmarcux.samples.sakila.business.ReservationBusiness;
import org.sanmarcux.samples.sakila.dto.AvailabilityDTO;
import org.sanmarcux.samples.sakila.dto.FilmDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springdoc.core.annotations.ParameterObject;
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
@Tag(name = "Films")
@RestController
@RequestMapping(ApiVersion.V1 + "/films")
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
    @Operation(summary = "List films, optionally by title")
    @ApiResponse(responseCode = "200", description = "A page of films")
    @ApiResponse(responseCode = "400", description = "Unknown sort property", content = @Content)
    @GetMapping
    public PagedModel<EntityModel<FilmDTO>> listFilms(@Parameter(description = "Part of the title, in any case")
                                                  @RequestParam(defaultValue = "") final String title,
                                                  @ParameterObject @SortDefault("filmId") final Pageable pageable) {
        LOG.info("Invoking Rest Service listFilms");

        return filmBusiness.list(title, pageable);
    }

    @Operation(summary = "Add a film")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "400", description = "The body sets filmId, or misses a required field", content = @Content)
    @ApiResponse(responseCode = "404", description = "Unknown language", content = @Content)
    @PostMapping
    public ResponseEntity<EntityModel<FilmDTO>> createFilm(@Valid @RequestBody final FilmDTO payload) {
        LOG.info("Invoking Rest Service createFilm");

        EntityModel<FilmDTO> film = filmBusiness.create(payload);

        return ResponseEntity
                .created(film.getRequiredLink(IanaLinkRelations.SELF).toUri())
                .body(film);
    }

    @Operation(summary = "Get a film")
    @ApiResponse(responseCode = "200", description = "The film")
    @ApiResponse(responseCode = "404", description = "Unknown film", content = @Content)
    @GetMapping("/{filmId}")
    public EntityModel<FilmDTO> getFilm(@PathVariable Integer filmId) {
        LOG.info("Invoking Rest Service getFilm");

        return filmBusiness.get(filmId);
    }

    @Operation(summary = "Check free copies in your store",
            description = "Your store comes from the login. Shows the price and the due date if rented today; a reserve link appears while a copy is free.")
    @ApiResponse(responseCode = "200", description = "Free copies, price and due date")
    @ApiResponse(responseCode = "404", description = "Unknown film", content = @Content)
    @GetMapping("/{filmId}/availability")
    public EntityModel<AvailabilityDTO> getAvailability(@PathVariable Integer filmId, final Principal principal) {
        LOG.info("Invoking Rest Service getAvailability");

        return reservationBusiness.availability(filmId, principal.getName());
    }
}
