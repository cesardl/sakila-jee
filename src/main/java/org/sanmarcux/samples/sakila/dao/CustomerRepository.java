package org.sanmarcux.samples.sakila.dao;

import jakarta.persistence.LockModeType;
import org.sanmarcux.samples.sakila.dao.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * Created on 28/04/2018.
 *
 * @author Cesardl
 */
public interface CustomerRepository extends JpaRepository<Customer, Integer> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Customer c where c.customerId = :customerId")
    Optional<Customer> findAndLock(@Param("customerId") Integer customerId);
}
