package org.sanmarcux.samples.sakila.business;

import org.sanmarcux.samples.sakila.controller.CustomerRestController;
import org.sanmarcux.samples.sakila.controller.FilmRestController;
import org.sanmarcux.samples.sakila.controller.RentalRestController;
import org.sanmarcux.samples.sakila.dto.RentalDTO;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@Component
public class RentalModelAssembler implements RepresentationModelAssembler<RentalDTO, EntityModel<RentalDTO>> {

    @Override
    public EntityModel<RentalDTO> toModel(RentalDTO rental) {
        EntityModel<RentalDTO> model = EntityModel.of(rental,
                linkTo(methodOn(RentalRestController.class).getRental(rental.getRentalId())).withSelfRel(),
                linkTo(methodOn(FilmRestController.class).getFilm(rental.getFilmId())).withRel("film"),
                linkTo(methodOn(CustomerRestController.class).one(rental.getCustomerId())).withRel("customer"));

        if (rental.getReturnDate() == null) {
            model.add(linkTo(methodOn(RentalRestController.class).getRental(rental.getRentalId())).slash("return").withRel("return"));
        }
        return model;
    }
}
