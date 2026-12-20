package org.sanmarcux.samples.sakila.dao;

import jakarta.persistence.LockModeType;
import org.sanmarcux.samples.sakila.dao.model.Inventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface InventoryRepository extends JpaRepository<Inventory, Integer> {

    /**
     * Only locks, never answers whether a copy is free. Keep it apart from {@link #findFree}:
     * a single "free copies FOR UPDATE" query passes with one copy, but with several it opens its
     * snapshot on the first row, then waits on the next one and hands the same copy out twice.
     * See threeCopiesGoToThreeCustomers in ReservationRestControllerTest.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inventory i where i.film.filmId = :filmId and i.store.storeId = :storeId order by i.inventoryId")
    List<Inventory> lockCopies(@Param("filmId") Integer filmId, @Param("storeId") Integer storeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inventory i where i.inventoryId = :inventoryId")
    Inventory lockCopy(@Param("inventoryId") Integer inventoryId);

    /** Neither rented nor held by an active reservation. */
    @Query("""
            select i from Inventory i
            where i.film.filmId = :filmId
              and i.store.storeId = :storeId
              and not exists (select 1 from Rental r where r.inventory = i and r.returnDate is null)
              and not exists (select 1 from Reservation h where h.inventory = i and h.rental is null and h.expiresAt > :now)
            order by i.inventoryId
            """)
    List<Inventory> findFree(@Param("filmId") Integer filmId, @Param("storeId") Integer storeId, @Param("now") LocalDateTime now);
}
