package org.sanmarcux.samples.sakila.business;

import org.sanmarcux.samples.sakila.dto.ActorDTO;
import org.sanmarcux.samples.sakila.dto.FilmDTO;
import org.springframework.data.domain.Pageable;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;

/**
 * Created on 21/04/2018.
 *
 * @author Cesardl
 */
public interface ActorBusiness {

    PagedModel<EntityModel<ActorDTO>> list(Pageable pageable);

    EntityModel<ActorDTO> create(ActorDTO payload);

    EntityModel<ActorDTO> modify(Integer actorId, ActorDTO payload);

    EntityModel<ActorDTO> get(Integer actorId);

    void delete(Integer actorId);

    void createFilmParticipation(Integer actorId, Integer filmId);

    EntityModel<FilmDTO> getFilm(Integer actorId, Integer filmId);

    void deleteFilm(Integer actorId, Integer filmId);
}
