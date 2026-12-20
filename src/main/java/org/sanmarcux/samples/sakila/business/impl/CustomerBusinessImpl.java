package org.sanmarcux.samples.sakila.business.impl;

import org.modelmapper.ModelMapper;
import org.sanmarcux.samples.sakila.business.CustomerBusiness;
import org.sanmarcux.samples.sakila.business.CustomerModelAssembler;
import org.sanmarcux.samples.sakila.dao.AddressRepository;
import org.sanmarcux.samples.sakila.dao.CustomerRepository;
import org.sanmarcux.samples.sakila.dao.StoreRepository;
import org.sanmarcux.samples.sakila.dao.model.Address;
import org.sanmarcux.samples.sakila.dao.model.Customer;
import org.sanmarcux.samples.sakila.dao.model.Store;
import org.sanmarcux.samples.sakila.dto.CustomerDTO;
import org.sanmarcux.samples.sakila.exceptions.CustomerNotFoundException;
import org.sanmarcux.samples.sakila.exceptions.OperationNotAllowedException;
import org.sanmarcux.samples.sakila.exceptions.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Created on 14/12/2025.
 *
 * @author Cesardl
 */
@Service
public class CustomerBusinessImpl implements CustomerBusiness {

    private final CustomerRepository customerRepository;
    private final AddressRepository addressRepository;
    private final StoreRepository storeRepository;
    private final CustomerModelAssembler assembler;
    private final PagedResourcesAssembler<Customer> pagedAssembler;
    private final ModelMapper modelMapper;
    private final Clock clock;

    @Autowired
    public CustomerBusinessImpl(CustomerRepository customerRepository, AddressRepository addressRepository, StoreRepository storeRepository, CustomerModelAssembler assembler, PagedResourcesAssembler<Customer> pagedAssembler, ModelMapper modelMapper, Clock clock) {
        this.customerRepository = customerRepository;
        this.addressRepository = addressRepository;
        this.storeRepository = storeRepository;
        this.assembler = assembler;
        this.pagedAssembler = pagedAssembler;
        this.modelMapper = modelMapper;
        this.clock = clock;
    }

    @Override
    public PagedModel<EntityModel<CustomerDTO>> findAll(final Pageable pageable) {
        return pagedAssembler.toModel(customerRepository.findAll(pageable), this::toModel);
    }

    @Override
    public EntityModel<CustomerDTO> save(CustomerDTO payload) {
        if (payload.getCustomerId() != null) {
            throw new OperationNotAllowedException();
        }

        Customer c = modelMapper.map(payload, Customer.class);

        // Both are @NotNull on CustomerDTO, so @Valid has already rejected a payload that
        // omits them. Resolve rather than trust: a client-supplied id that does not exist
        // would otherwise fail late, as a foreign key violation.
        c.setStore(resolveStore(payload.getStore().getStoreId()));
        c.setAddress(resolveAddress(payload.getAddress().getAddressId()));

        // customer.active is NOT NULL DEFAULT TRUE, but the entity field is a primitive, so
        // an omitted flag reached the insert as an explicit 0 and every customer created
        // through the API was born inactive. Absent now means the column default.
        c.setActive(payload.getActive() == null || payload.getActive());

        // create_date is the one timestamp the schema does NOT default; last_update is
        // DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP and is mapped read-only.
        c.setCreateDate(LocalDateTime.now(clock));

        return toModel(customerRepository.save(c));
    }

    public EntityModel<CustomerDTO> get(final Integer customerId) {
        return customerRepository.findById(customerId)
                .map(this::toModel)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));
    }

    @Transactional
    @Override
    public EntityModel<CustomerDTO> modify(final Integer id, final CustomerDTO payload) {
        // An id in the body that disagrees with the URL is a client mistake, not something
        // to silently discard. save() already rejects a client-supplied id; the two write
        // paths should not disagree about that.
        if (payload.getCustomerId() != null && !payload.getCustomerId().equals(id)) {
            throw new OperationNotAllowedException("The customer id in the payload does not match the URL");
        }

        Customer managedCustomer = customerRepository.findById(id).orElseThrow(() -> new CustomerNotFoundException(id));

        if (payload.getAddress().getAddressId() != null) {
            managedCustomer.setAddress(resolveAddress(payload.getAddress().getAddressId()));
        }

        if (payload.getStore().getStoreId() != null) {
            managedCustomer.setStore(resolveStore(payload.getStore().getStoreId()));
        }

        modelMapper.map(payload, managedCustomer);

        // Same contract as save(): active is boxed so absent means the column default,
        // not "leave whatever was already there" -- ModelMapper's skip-null merge above
        // would otherwise preserve the old value instead of applying the default.
        managedCustomer.setActive(payload.getActive() == null || payload.getActive());

        return toModel(customerRepository.save(managedCustomer));
    }

    @Override
    public void deleteCustomer(final Integer id) {
        customerRepository.deleteById(id);
    }

    private EntityModel<CustomerDTO> toModel(final Customer customer) {
        return assembler.toModel(modelMapper.map(customer, CustomerDTO.class));
    }

    private Store resolveStore(final Integer storeId) {
        return storeRepository.findById(storeId)
                .orElseThrow(() -> new ResourceNotFoundException("Store not found"));
    }

    private Address resolveAddress(final Integer addressId) {
        return addressRepository.findById(addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found"));
    }
}
