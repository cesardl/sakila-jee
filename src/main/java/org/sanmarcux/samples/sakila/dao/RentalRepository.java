package org.sanmarcux.samples.sakila.dao;

import jakarta.persistence.LockModeType;
import org.sanmarcux.samples.sakila.dao.model.Rental;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface RentalRepository extends JpaRepository<Rental, Integer> {

    // "Find Overdue DVDs" from the Sakila manual. Due today is not overdue yet, hence the
    // comparison against midnight rather than the current time.
    String OVERDUE = """
            where r.returnDate is null
              and (:customerId is null or r.customer.customerId = :customerId)
              and r.rentalDate + r.inventory.film.rentalDuration day < :startOfToday
            """;

    @Query(value = """
            select r from Rental r
              join fetch r.inventory i
              join fetch i.film f
              join fetch f.languageByLanguageId
              join fetch r.customer c
              join fetch c.address
            """ + OVERDUE + " order by f.title, r.rentalId",
            countQuery = "select count(r) from Rental r " + OVERDUE)
    Page<Rental> findOverdue(@Param("customerId") Integer customerId, @Param("startOfToday") LocalDateTime startOfToday, Pageable pageable);

    @Query("select count(r) from Rental r " + OVERDUE)
    long countOverdue(@Param("customerId") Integer customerId, @Param("startOfToday") LocalDateTime startOfToday);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Rental r where r.rentalId = :rentalId")
    Optional<Rental> findAndLock(@Param("rentalId") Integer rentalId);

    Optional<Rental> findFirstByInventoryInventoryIdAndReturnDateIsNullOrderByRentalIdDesc(Integer inventoryId);
}
