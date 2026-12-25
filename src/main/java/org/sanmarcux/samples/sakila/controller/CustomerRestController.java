package org.sanmarcux.samples.sakila.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.sanmarcux.samples.sakila.business.CustomerBusiness;
import org.sanmarcux.samples.sakila.dto.CustomerDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.SortDefault;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Created on 14/12/2025.
 *
 * @author Cesardl
 */
@Tag(name = "Customers")
@RestController
@RequestMapping(ApiVersion.V1 + "/customers")
public class CustomerRestController {

    private static final Logger LOG = LoggerFactory.getLogger(CustomerRestController.class);

    private final CustomerBusiness business;

    public CustomerRestController(CustomerBusiness business) {
        this.business = business;
    }

    // Aggregate root
    // tag::get-aggregate-root[]
    @Operation(summary = "List customers")
    @ApiResponse(responseCode = "200", description = "A page of customers")
    @ApiResponse(responseCode = "400", description = "Unknown sort property", content = @Content)
    @GetMapping
    public PagedModel<EntityModel<CustomerDTO>> all(@ParameterObject @SortDefault("customerId") final Pageable pageable) {
        LOG.info("Invoking Rest Service listCustomers");
        return business.findAll(pageable);
    }
    // end::get-aggregate-root[]

    @Operation(summary = "Add a customer")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "400", description = "The body sets customerId, or misses a required field", content = @Content)
    @ApiResponse(responseCode = "404", description = "Unknown store or address", content = @Content)
    @PostMapping()
    public ResponseEntity<EntityModel<CustomerDTO>> newCustomer(@Valid @RequestBody CustomerDTO newCustomer) {
        LOG.info("Invoking Rest Service createCustomer");

        EntityModel<CustomerDTO> entityModel = business.save(newCustomer);

        return ResponseEntity
                .created(entityModel.getRequiredLink(IanaLinkRelations.SELF).toUri()) //
                .body(entityModel);
    }

    // Single item
    @Operation(summary = "Get a customer")
    @ApiResponse(responseCode = "200", description = "The customer")
    @ApiResponse(responseCode = "404", description = "Unknown customer", content = @Content)
    @GetMapping("/{id}")
    public EntityModel<CustomerDTO> one(@PathVariable Integer id) {
        LOG.info("Invoking Rest Service getCustomer");
        return business.get(id);
    }

    @Operation(summary = "Replace a customer")
    @ApiResponse(responseCode = "200", description = "Replaced")
    @ApiResponse(responseCode = "400", description = "The id in the body differs from the URL, or a required field is missing", content = @Content)
    @ApiResponse(responseCode = "404", description = "Unknown customer, store or address", content = @Content)
    @PutMapping("/{id}")
    public ResponseEntity<EntityModel<CustomerDTO>> replaceCustomer(@Valid @RequestBody CustomerDTO newCustomer, @PathVariable Integer id) {
        LOG.info("Invoking Rest Service modifyCustomer");

        EntityModel<CustomerDTO> entityModel = business.modify(id, newCustomer);

        // 200, not 201: this replaces an existing customer. 201 is for newCustomer, which
        // is the only path here that brings a resource into existence.
        return ResponseEntity.ok(entityModel);
    }

    @Operation(summary = "Delete a customer")
    @ApiResponse(responseCode = "204", description = "Deleted, or it did not exist")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCustomer(@PathVariable Integer id) {
        LOG.info("Invoking Rest Service deleteCustomer");
        business.deleteCustomer(id);
        return ResponseEntity.noContent().build();
    }
}
