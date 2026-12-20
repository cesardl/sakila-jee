package org.sanmarcux.samples.sakila.business;

import org.junit.jupiter.api.Test;
import org.sanmarcux.samples.sakila.dao.model.Film;
import org.sanmarcux.samples.sakila.dao.model.Inventory;
import org.sanmarcux.samples.sakila.dao.model.Rental;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class LateFeePolicyTest {

    private static final LocalDate RENTED = LocalDate.of(2026, 3, 1);

    private final LateFeePolicy policy = new LateFeePolicy();

    @Test
    public void countsCalendarDaysAfterTheDueDate() {
        Rental rental = rental(); // 3 days, due on March 4th

        assertFee(rental, RENTED.plusDays(3), 0, "0.00");
        assertFee(rental, RENTED.plusDays(4), 1, "1.00");
        assertFee(rental, RENTED.plusDays(10), 7, "7.00");
    }

    @Test
    public void neverExceedsTheReplacementCost() {
        assertFee(rental(), RENTED.plusYears(20), 7302, "19.99");
    }

    @Test
    public void stopsCountingOnceReturned() {
        Rental rental = rental();
        rental.setReturnDate(RENTED.plusDays(5).atTime(9, 0));

        assertFee(rental, RENTED.plusDays(300), 2, "2.00");
    }

    private void assertFee(Rental rental, LocalDate today, long days, String fee) {
        assertEquals(days, policy.daysLate(rental, today));
        assertEquals(new BigDecimal(fee), policy.fee(rental, today));
    }

    private static Rental rental() {
        Film film = new Film();
        film.setRentalDuration((byte) 3);
        film.setReplacementCost(new BigDecimal("19.99"));
        Inventory inventory = new Inventory();
        inventory.setFilm(film);
        Rental rental = new Rental();
        rental.setInventory(inventory);
        rental.setRentalDate(RENTED.atTime(23, 30));
        return rental;
    }
}
