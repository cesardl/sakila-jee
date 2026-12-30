package org.sanmarcux.samples.sakila.business;

import org.sanmarcux.samples.sakila.controller.ActorRestController;
import org.sanmarcux.samples.sakila.dto.ActorDTO;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@Component
public class ActorModelAssembler implements RepresentationModelAssembler<ActorDTO, EntityModel<ActorDTO>> {

    @Override
    public EntityModel<ActorDTO> toModel(ActorDTO actor) {
        return EntityModel.of(actor,
                // Not methodOn(...).getActor(id, detail), which would add ?detail= to the link.
                linkTo(ActorRestController.class).slash(actor.getActorId()).withSelfRel(),
                linkTo(ActorRestController.class).withRel("actors"),
                linkTo(methodOn(ActorRestController.class).listActorFilms(actor.getActorId())).withRel("films"));
    }
}
