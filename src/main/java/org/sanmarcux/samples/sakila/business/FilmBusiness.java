package org.sanmarcux.samples.sakila.business;

import org.sanmarcux.samples.sakila.dto.FilmDTO;
import org.springframework.data.domain.Pageable;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;

/**
 * Created on 29/04/2018.
 *
 * @author Cesardl
 */
public interface FilmBusiness {

    PagedModel<EntityModel<FilmDTO>> list(String title, Pageable pageable);

    EntityModel<FilmDTO> create(FilmDTO payload);

    CollectionModel<EntityModel<FilmDTO>> findFilmsByActor(Integer actorId);

    EntityModel<FilmDTO> get(Integer filmId);
}
