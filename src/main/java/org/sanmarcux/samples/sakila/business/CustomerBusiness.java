package org.sanmarcux.samples.sakila.business;

import org.sanmarcux.samples.sakila.dto.CustomerDTO;
import org.springframework.data.domain.Pageable;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;

/**
 * Created on 14/12/2025.
 *
 * @author Cesardl
 */
public interface CustomerBusiness {

    PagedModel<EntityModel<CustomerDTO>> findAll(Pageable pageable);

    EntityModel<CustomerDTO> save(CustomerDTO payload);

    EntityModel<CustomerDTO> get(Integer customerId);

    EntityModel<CustomerDTO> modify(Integer id, CustomerDTO payload);

    void deleteCustomer(Integer id);
}
