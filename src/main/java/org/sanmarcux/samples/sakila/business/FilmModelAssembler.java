package org.sanmarcux.samples.sakila.business;

import org.sanmarcux.samples.sakila.controller.FilmRestController;
import org.sanmarcux.samples.sakila.dto.FilmDTO;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@Component
public class FilmModelAssembler implements RepresentationModelAssembler<FilmDTO, EntityModel<FilmDTO>> {

    @Override
    public EntityModel<FilmDTO> toModel(FilmDTO film) {
        return EntityModel.of(film,
                linkTo(methodOn(FilmRestController.class).getFilm(film.getFilmId())).withSelfRel(),
                linkTo(methodOn(FilmRestController.class).getFilm(film.getFilmId())).slash("availability").withRel("availability"),
                linkTo(FilmRestController.class).withRel("films"));
    }
}
