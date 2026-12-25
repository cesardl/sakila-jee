package org.sanmarcux.samples.sakila.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.sanmarcux.samples.sakila.business.RentalBusiness;
import org.sanmarcux.samples.sakila.dto.RentalDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@Tag(name = "Rentals")
@RestController
@RequestMapping(ApiVersion.V1 + "/rentals")
public class RentalRestController {

    private static final Logger LOG = LoggerFactory.getLogger(RentalRestController.class);

    private final RentalBusiness rentalBusiness;

    public RentalRestController(RentalBusiness rentalBusiness) {
        this.rentalBusiness = rentalBusiness;
    }

    @Operation(summary = "Get a rental")
    @ApiResponse(responseCode = "200", description = "The rental")
    @ApiResponse(responseCode = "404", description = "Unknown rental", content = @Content)
    @GetMapping("/{rentalId}")
    public EntityModel<RentalDTO> getRental(@PathVariable Integer rentalId) {
        LOG.info("Invoking Rest Service getRental");

        return rentalBusiness.get(rentalId);
    }

    /**
     * The DVD on the counter carries its inventory id, not the id of the rental.
     */
    @Operation(summary = "Find the open rental of a copy",
            description = "Use the inventory id on the DVD at the counter.")
    @ApiResponse(responseCode = "200", description = "The open rental")
    @ApiResponse(responseCode = "404", description = "That copy is not rented", content = @Content)
    @GetMapping("/open")
    public EntityModel<RentalDTO> getOpenRental(@Parameter(description = "Inventory id of the copy") @RequestParam final Integer inventoryId) {
        LOG.info("Invoking Rest Service getOpenRental");

        return rentalBusiness.findOpen(inventoryId);
    }

    @Operation(summary = "List overdue rentals",
            description = "Sorted by film title, as in the Sakila manual; any sort is ignored.")
    @ApiResponse(responseCode = "200", description = "A page of overdue rentals")
    @GetMapping("/overdue")
    public PagedModel<EntityModel<RentalDTO>> listOverdue(@Parameter(description = "Only this customer's rentals")
                                                          @RequestParam(required = false) final Integer customerId,
                                                          @ParameterObject final Pageable pageable) {
        LOG.info("Invoking Rest Service listOverdue");

        return rentalBusiness.findOverdue(customerId, pageable);
    }

    /**
     * PUT, not POST: sending it twice leaves the same result as sending it once.
     */
    @Operation(summary = "Return a DVD and charge any late fee",
            description = "$1 per day late, up to the replacement cost. Sending it again changes nothing.")
    @ApiResponse(responseCode = "200", description = "Returned, with any late fee")
    @ApiResponse(responseCode = "404", description = "Unknown rental", content = @Content)
    @PutMapping("/{rentalId}/return")
    public EntityModel<RentalDTO> returnRental(@PathVariable Integer rentalId, final Principal principal) {
        LOG.info("Invoking Rest Service returnRental");

        return rentalBusiness.giveBack(rentalId, principal.getName());
    }
}
