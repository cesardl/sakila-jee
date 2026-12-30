package org.sanmarcux.samples.sakila.business.impl;

import org.modelmapper.ModelMapper;
import org.sanmarcux.samples.sakila.business.ActorBusiness;
import org.sanmarcux.samples.sakila.business.ActorModelAssembler;
import org.sanmarcux.samples.sakila.business.FilmInfoParser;
import org.sanmarcux.samples.sakila.business.FilmModelAssembler;
import org.sanmarcux.samples.sakila.dao.ActorInfoRepository;
import org.sanmarcux.samples.sakila.dao.ActorRepository;
import org.sanmarcux.samples.sakila.dao.FilmActorRepository;
import org.sanmarcux.samples.sakila.dao.model.Actor;
import org.sanmarcux.samples.sakila.dao.model.FilmActor;
import org.sanmarcux.samples.sakila.dao.model.FilmActorId;
import org.sanmarcux.samples.sakila.dto.ActorDTO;
import org.sanmarcux.samples.sakila.dto.Detail;
import org.sanmarcux.samples.sakila.dto.FilmDTO;
import org.sanmarcux.samples.sakila.exceptions.ActorNotFoundException;
import org.sanmarcux.samples.sakila.exceptions.OperationNotAllowedException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Created on 21/04/2018.
 *
 * @author Cesardl
 */
@Service
public class ActorBusinessImpl implements ActorBusiness {

    private final ActorRepository actorRepository;
    private final ActorInfoRepository actorInfoRepository;
    private final FilmActorRepository filmActorRepository;
    private final ActorModelAssembler assembler;
    private final FilmModelAssembler filmAssembler;
    private final PagedResourcesAssembler<Actor> pagedAssembler;
    private final ModelMapper modelMapper;

    // public, not private: @Transactional on modify() makes Spring CGLIB-proxy this class,
    // and CGLIB cannot subclass a type whose only constructor is private.
    @Autowired
    public ActorBusinessImpl(ActorRepository actorRepository,
                              ActorInfoRepository actorInfoRepository,
                              FilmActorRepository filmActorRepository,
                              ActorModelAssembler assembler,
                              FilmModelAssembler filmAssembler,
                              PagedResourcesAssembler<Actor> pagedAssembler,
                              ModelMapper modelMapper) {
        this.actorRepository = actorRepository;
        this.actorInfoRepository = actorInfoRepository;
        this.filmActorRepository = filmActorRepository;
        this.assembler = assembler;
        this.filmAssembler = filmAssembler;
        this.pagedAssembler = pagedAssembler;
        this.modelMapper = modelMapper;
    }

    @Override
    public PagedModel<EntityModel<ActorDTO>> list(final Pageable pageable) {
        return pagedAssembler.toModel(actorRepository.findAll(pageable), this::toModel);
    }

    @Override
    public EntityModel<ActorDTO> create(final ActorDTO payload) {
        if (payload.getActorId() != null) {
            throw new OperationNotAllowedException();
        }

        return toModel(actorRepository.save(modelMapper.map(payload, Actor.class)));
    }

    @Transactional
    @Override
    public EntityModel<ActorDTO> modify(final Integer actorId, final ActorDTO payload) {
        // An id in the body that disagrees with the URL is a client mistake, not something
        // to silently discard. create() already rejects a client-supplied id; the two write
        // paths should not disagree about that.
        if (payload.getActorId() != null && !payload.getActorId().equals(actorId)) {
            throw new OperationNotAllowedException("The actor id in the payload does not match the URL");
        }

        // PATCH is a partial update, so merge onto the managed row instead of mapping the
        // payload onto a fresh Actor: that nulled every field the caller left out, which
        // wiped first_name/last_name and blew up on the NOT NULL last_update.
        // ModelMapper is configured with skipNullEnabled, so absent fields are left alone.
        Actor actor = actorRepository.findById(actorId)
                .orElseThrow(() -> new ActorNotFoundException(actorId));

        modelMapper.map(payload, actor);
        actor.setActorId(actorId);

        return toModel(actorRepository.save(actor));
    }

    @Override
    public EntityModel<ActorDTO> get(final Integer actorId, final Detail detail) {
        ActorDTO actor = actorRepository.findById(actorId)
                .map(found -> modelMapper.map(found, ActorDTO.class))
                .orElseThrow(() -> new ActorNotFoundException(actorId));

        if (detail == Detail.FULL) {
            actorInfoRepository.findById(actorId)
                    .ifPresent(info -> actor.setFilmsByCategory(FilmInfoParser.parse(info.getFilmInfo())));
        }

        return assembler.toModel(actor);
    }

    @Override
    public void delete(final Integer actorId) {
        actorRepository.deleteById(actorId);
    }

    @Override
    public void createFilmParticipation(final Integer actorId, final Integer filmId) {
        FilmActor filmActor = new FilmActor();
        filmActor.setId(new FilmActorId(actorId, filmId));
        filmActorRepository.save(filmActor);
    }

    @Override
    public EntityModel<FilmDTO> getFilm(final Integer actorId, final Integer filmId) {
        return filmActorRepository.findByIdFetchingFilm(new FilmActorId(actorId, filmId))
                .map(filmActor -> modelMapper.map(filmActor.getFilm(), FilmDTO.class))
                .map(filmAssembler::toModel)
                .orElseThrow(() -> new OperationNotAllowedException("The actor doesn't participate in film"));
    }

    @Override
    public void deleteFilm(final Integer actorId, final Integer filmId) {
        filmActorRepository.deleteById(new FilmActorId(actorId, filmId));
    }

    private EntityModel<ActorDTO> toModel(final Actor actor) {
        return assembler.toModel(modelMapper.map(actor, ActorDTO.class));
    }
}
