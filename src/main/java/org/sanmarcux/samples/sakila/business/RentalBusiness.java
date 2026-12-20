package org.sanmarcux.samples.sakila.business;

import org.sanmarcux.samples.sakila.dto.RentalDTO;
import org.springframework.data.domain.Pageable;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;

public interface RentalBusiness {

    EntityModel<RentalDTO> get(Integer rentalId);

    EntityModel<RentalDTO> findOpen(Integer inventoryId);

    /**
     * @param customerId optional, {@code null} for every customer
     */
    PagedModel<EntityModel<RentalDTO>> findOverdue(Integer customerId, Pageable pageable);

    /**
     * Idempotent: returning a DVD that is already back changes nothing and charges nothing.
     */
    EntityModel<RentalDTO> giveBack(Integer rentalId, String username);
}
