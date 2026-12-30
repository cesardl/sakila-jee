package org.sanmarcux.samples.sakila.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.sanmarcux.samples.sakila.business.ActorBusiness;
import org.sanmarcux.samples.sakila.business.FilmBusiness;
import org.sanmarcux.samples.sakila.dto.ActorDTO;
import org.sanmarcux.samples.sakila.dto.Detail;
import org.sanmarcux.samples.sakila.dto.FilmDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.SortDefault;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Created on 21/04/2018.
 *
 * @author Cesardl
 */
@Tag(name = "Actors")
@RestController
@RequestMapping(ApiVersion.V1 + "/actors")
public class ActorRestController {

    private static final Logger LOG = LoggerFactory.getLogger(ActorRestController.class);

    private final ActorBusiness actorBusiness;
    private final FilmBusiness filmBusiness;

    @Autowired
    public ActorRestController(ActorBusiness actorBusiness, FilmBusiness filmBusiness) {
        this.actorBusiness = actorBusiness;
        this.filmBusiness = filmBusiness;
    }

    /**
     * List of actors obtained from database.
     *
     * @return actors
     */
    @Operation(summary = "List actors")
    @ApiResponse(responseCode = "200", description = "A page of actors")
    @ApiResponse(responseCode = "400", description = "Unknown sort property", content = @Content)
    @GetMapping
    public PagedModel<EntityModel<ActorDTO>> listActors(@ParameterObject @SortDefault("actorId") final Pageable pageable) {
        LOG.info("Invoking Rest Service listActors");

        return actorBusiness.list(pageable);
    }

    /**
     * Create a new actor and save it in the database.
     *
     * @param payload request body
     * @return a created actor
     */
    @Operation(summary = "Add an actor")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "400", description = "The body sets actorId, or misses a required field", content = @Content)
    @PostMapping
    public ResponseEntity<EntityModel<ActorDTO>> createActor(@Valid @RequestBody final ActorDTO payload) {
        LOG.info("Invoking Rest Service createActor");

        EntityModel<ActorDTO> actor = actorBusiness.create(payload);

        return ResponseEntity
                .created(actor.getRequiredLink(IanaLinkRelations.SELF).toUri())
                .body(actor);
    }

    /**
     * Read an actor by id from the database.
     *
     * @param actorId actor resource id
     * @param detail  {@code full} adds the actor's films by category
     * @return an actor
     */
    @Operation(summary = "Get an actor",
            description = "detail=full adds filmsByCategory. A film without a category is not in it; "
                    + "the actor's films link lists them all.")
    @ApiResponse(responseCode = "200", description = "The actor")
    @ApiResponse(responseCode = "400", description = "detail is not simple or full", content = @Content)
    @ApiResponse(responseCode = "404", description = "Unknown actor", content = @Content)
    @GetMapping("/{actorId}")
    public EntityModel<ActorDTO> getActor(@PathVariable final Integer actorId,
                                          @Parameter(description = "full adds the films by category")
                                          @RequestParam(defaultValue = "simple") final Detail detail) {
        LOG.info("Invoking Rest Service getActor");
        return actorBusiness.get(actorId, detail);
    }

    /**
     * Update an actor record in the database.
     *
     * @param actorId actor resource id
     * @param payload request body
     * @return a modified actor
     */
    @Operation(summary = "Change some fields of an actor",
            description = "Fields left out keep their value.")
    @ApiResponse(responseCode = "200", description = "Changed")
    @ApiResponse(responseCode = "400", description = "The id in the body differs from the URL", content = @Content)
    @ApiResponse(responseCode = "404", description = "Unknown actor", content = @Content)
    @PatchMapping("/{actorId}")
    public EntityModel<ActorDTO> modifyActor(@PathVariable final Integer actorId, @RequestBody final ActorDTO payload) {
        LOG.info("Invoking Rest Service modifyActor");
        return actorBusiness.modify(actorId, payload);
    }

    /**
     * Delete an actor from the database.
     *
     * @param actorId actor resource id
     */
    @Operation(summary = "Delete an actor")
    @ApiResponse(responseCode = "204", description = "Deleted, or it did not exist")
    @DeleteMapping("/{actorId}")
    public ResponseEntity<Void> deleteActor(@PathVariable final Integer actorId) {
        LOG.info("Invoking Rest Service deleteActor");
        actorBusiness.delete(actorId);

        // 204, matching DELETE /customers/{id}: there is no body, and a client should be
        // able to treat DELETE the same way across every resource.
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "List an actor's films")
    @ApiResponse(responseCode = "200", description = "The actor's films")
    @ApiResponse(responseCode = "404", description = "Unknown actor", content = @Content)
    @GetMapping("/{actorId}/films")
    public CollectionModel<EntityModel<FilmDTO>> listActorFilms(@PathVariable final Integer actorId) {
        LOG.info("Invoking Rest Service listActorFilms");
        return filmBusiness.findFilmsByActor(actorId);
    }

    @Operation(summary = "Get one film of an actor")
    @ApiResponse(responseCode = "200", description = "The film")
    @ApiResponse(responseCode = "400", description = "The actor is not in that film", content = @Content)
    @GetMapping("/{actorId}/films/{filmId}")
    public EntityModel<FilmDTO> getActorFilm(@PathVariable final Integer actorId, @PathVariable final Integer filmId) {
        LOG.info("Invoking Rest Service getActorFilm");

        return actorBusiness.getFilm(actorId, filmId);
    }

    @Operation(summary = "Add the actor to a film",
            description = "Only the ids in the URL are used; the body is ignored.")
    @ApiResponse(responseCode = "200", description = "Added")
    @PutMapping("/{actorId}/films/{filmId}")
    public ResponseEntity<Void> modifyActorFilm(@PathVariable final Integer actorId, @PathVariable final Integer filmId, @RequestBody final FilmDTO payload) {
        LOG.info("Invoking Rest Service modifyActorFilm");

        actorBusiness.createFilmParticipation(actorId, filmId);

        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Remove the actor from a film")
    @ApiResponse(responseCode = "204", description = "Removed, or the actor was not in it")
    @DeleteMapping("/{actorId}/films/{filmId}")
    public ResponseEntity<Void> deleteActorFilm(@PathVariable final Integer actorId, @PathVariable final Integer filmId) {
        LOG.info("Invoking Rest Service deleteActorFilm");
        actorBusiness.deleteFilm(actorId, filmId);

        return ResponseEntity.noContent().build();
    }
}
