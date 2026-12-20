package org.sanmarcux.samples.sakila.dao;

import jakarta.persistence.LockModeType;
import org.sanmarcux.samples.sakila.dao.model.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Integer> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r where r.reservationId = :reservationId")
    Optional<Reservation> findAndLock(@Param("reservationId") Integer reservationId);

    @Query("""
            select r from Reservation r
            where r.customer.customerId = :customerId
              and r.inventory.film.filmId = :filmId
              and r.inventory.store.storeId = :storeId
              and r.rental is null
              and r.expiresAt > :now
            order by r.reservationId
            """)
    List<Reservation> findActive(@Param("customerId") Integer customerId, @Param("filmId") Integer filmId,
                                 @Param("storeId") Integer storeId, @Param("now") LocalDateTime now);
}
