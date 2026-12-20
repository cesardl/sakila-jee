package org.sanmarcux.samples.sakila.controller;

import org.sanmarcux.samples.sakila.business.RentalBusiness;
import org.sanmarcux.samples.sakila.dto.RentalDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/rentals")
public class RentalRestController {

    private static final Logger LOG = LoggerFactory.getLogger(RentalRestController.class);

    private final RentalBusiness rentalBusiness;

    public RentalRestController(RentalBusiness rentalBusiness) {
        this.rentalBusiness = rentalBusiness;
    }

    @GetMapping("/{rentalId}")
    public EntityModel<RentalDTO> getRental(@PathVariable Integer rentalId) {
        LOG.info("Invoking Rest Service getRental");

        return rentalBusiness.get(rentalId);
    }

    /**
     * The DVD on the counter carries its inventory id, not the id of the rental.
     */
    @GetMapping("/open")
    public EntityModel<RentalDTO> getOpenRental(@RequestParam final Integer inventoryId) {
        LOG.info("Invoking Rest Service getOpenRental");

        return rentalBusiness.findOpen(inventoryId);
    }

    @GetMapping("/overdue")
    public PagedModel<EntityModel<RentalDTO>> listOverdue(@RequestParam(required = false) final Integer customerId,
                                                          final Pageable pageable) {
        LOG.info("Invoking Rest Service listOverdue");

        return rentalBusiness.findOverdue(customerId, pageable);
    }

    /**
     * PUT, not POST: sending it twice leaves the same result as sending it once.
     */
    @PutMapping("/{rentalId}/return")
    public EntityModel<RentalDTO> returnRental(@PathVariable Integer rentalId, final Principal principal) {
        LOG.info("Invoking Rest Service returnRental");

        return rentalBusiness.giveBack(rentalId, principal.getName());
    }
}
