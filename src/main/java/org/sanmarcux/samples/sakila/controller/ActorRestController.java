package org.sanmarcux.samples.sakila.controller;

import jakarta.validation.Valid;
import org.sanmarcux.samples.sakila.business.ActorBusiness;
import org.sanmarcux.samples.sakila.business.FilmBusiness;
import org.sanmarcux.samples.sakila.dto.ActorDTO;
import org.sanmarcux.samples.sakila.dto.FilmDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
@RestController
@RequestMapping("/actors")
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
    @GetMapping
    public PagedModel<EntityModel<ActorDTO>> listActors(@SortDefault("actorId") final Pageable pageable) {
        LOG.info("Invoking Rest Service listActors");

        return actorBusiness.list(pageable);
    }

    /**
     * Create a new actor and save it in the database.
     *
     * @param payload request body
     * @return a created actor
     */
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
     * @return an actor
     */
    @GetMapping("/{actorId}")
    public EntityModel<ActorDTO> getActor(@PathVariable Integer actorId) {
        LOG.info("Invoking Rest Service getActor");
        return actorBusiness.get(actorId);
    }

    /**
     * Update an actor record in the database.
     *
     * @param actorId actor resource id
     * @param payload request body
     * @return a modified actor
     */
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
    @DeleteMapping("/{actorId}")
    public ResponseEntity<?> deleteActor(@PathVariable final Integer actorId) {
        LOG.info("Invoking Rest Service deleteActor");
        actorBusiness.delete(actorId);

        // 204, matching DELETE /customers/{id}: there is no body, and a client should be
        // able to treat DELETE the same way across every resource.
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{actorId}/films")
    public CollectionModel<EntityModel<FilmDTO>> listActorFilms(@PathVariable final Integer actorId) {
        LOG.info("Invoking Rest Service listActorFilms");
        return filmBusiness.findFilmsByActor(actorId);
    }

    @GetMapping("/{actorId}/films/{filmId}")
    public EntityModel<FilmDTO> getActorFilm(@PathVariable final Integer actorId, @PathVariable final Integer filmId) {
        LOG.info("Invoking Rest Service getActorFilm");

        return actorBusiness.getFilm(actorId, filmId);
    }

    @PutMapping("/{actorId}/films/{filmId}")
    public ResponseEntity<?> modifyActorFilm(@PathVariable final Integer actorId, @PathVariable final Integer filmId, @RequestBody final FilmDTO payload) {
        LOG.info("Invoking Rest Service modifyActorFilm");

        actorBusiness.createFilmParticipation(actorId, filmId);

        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{actorId}/films/{filmId}")
    public ResponseEntity<?> deleteActorFilm(@PathVariable final Integer actorId, @PathVariable final Integer filmId) {
        LOG.info("Invoking Rest Service deleteActorFilm");
        actorBusiness.deleteFilm(actorId, filmId);

        return ResponseEntity.noContent().build();
    }
}
