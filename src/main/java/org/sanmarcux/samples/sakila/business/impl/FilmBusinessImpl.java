package org.sanmarcux.samples.sakila.business.impl;

import org.modelmapper.ModelMapper;
import org.sanmarcux.samples.sakila.business.FilmBusiness;
import org.sanmarcux.samples.sakila.business.FilmModelAssembler;
import org.sanmarcux.samples.sakila.controller.ActorRestController;
import org.sanmarcux.samples.sakila.dao.ActorRepository;
import org.sanmarcux.samples.sakila.dao.FilmRepository;
import org.sanmarcux.samples.sakila.dao.LanguageRepository;
import org.sanmarcux.samples.sakila.dao.model.Film;
import org.sanmarcux.samples.sakila.dao.model.Language;
import org.sanmarcux.samples.sakila.dto.FilmDTO;
import org.sanmarcux.samples.sakila.exceptions.ActorNotFoundException;
import org.sanmarcux.samples.sakila.exceptions.FilmNotFoundException;
import org.sanmarcux.samples.sakila.exceptions.LanguageNotFoundException;
import org.sanmarcux.samples.sakila.exceptions.OperationNotAllowedException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.stereotype.Service;

import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/**
 * Created on 29/04/2018.
 *
 * @author Cesardl
 */
@Service
public class FilmBusinessImpl implements FilmBusiness {

    private final FilmRepository filmRepository;
    private final ActorRepository actorRepository;
    private final LanguageRepository languageRepository;
    private final FilmModelAssembler assembler;
    private final PagedResourcesAssembler<Film> pagedAssembler;
    private final ModelMapper modelMapper;

    @Autowired
    private FilmBusinessImpl(FilmRepository filmRepository,
                             ActorRepository actorRepository,
                             LanguageRepository languageRepository,
                             FilmModelAssembler assembler,
                             PagedResourcesAssembler<Film> pagedAssembler,
                             ModelMapper modelMapper) {
        this.filmRepository = filmRepository;
        this.actorRepository = actorRepository;
        this.languageRepository = languageRepository;
        this.assembler = assembler;
        this.pagedAssembler = pagedAssembler;
        this.modelMapper = modelMapper;
    }

    @Override
    public PagedModel<EntityModel<FilmDTO>> list(final String title, final Pageable pageable) {
        // An empty title matches every film, so the filter needs no second code path. Case is
        // ignored by the column collation.
        return pagedAssembler.toModel(filmRepository.findByTitleContaining(title, pageable), this::toModel);
    }

    @Override
    public EntityModel<FilmDTO> create(final FilmDTO payload) {
        if (payload.getFilmId() != null) {
            throw new OperationNotAllowedException();
        }

        Film filmToSave = modelMapper.map(payload, Film.class);

        Language language = languageRepository.findById(payload.getLanguage().getId().byteValue())
                .orElseThrow(LanguageNotFoundException::new);

        filmToSave.setLanguageByLanguageId(language);

        return toModel(filmRepository.save(filmToSave));
    }

    @Override
    public CollectionModel<EntityModel<FilmDTO>> findFilmsByActor(final Integer actorId) {
        // Without this an unknown actor is a 200 whose "actor" link leads to a 404.
        if (!actorRepository.existsById(actorId)) {
            throw new ActorNotFoundException(actorId);
        }

        List<EntityModel<FilmDTO>> films = filmRepository.findAllByActor(actorId).stream()
                .map(this::toModel)
                .toList();

        return CollectionModel.of(films,
                linkTo(methodOn(ActorRestController.class).listActorFilms(actorId)).withSelfRel(),
                linkTo(methodOn(ActorRestController.class).getActor(actorId)).withRel("actor"));
    }

    @Override
    public EntityModel<FilmDTO> get(final Integer filmId) {
        return filmRepository.findById(filmId)
                .map(this::toModel)
                .orElseThrow(() -> new FilmNotFoundException(filmId));
    }

    private EntityModel<FilmDTO> toModel(final Film film) {
        return assembler.toModel(modelMapper.map(film, FilmDTO.class));
    }
}
