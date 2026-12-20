package org.sanmarcux.samples.sakila.business;

import org.sanmarcux.samples.sakila.dao.model.Film;
import org.sanmarcux.samples.sakila.dao.model.Rental;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * One dollar per calendar day late, never more than the film's replacement cost.
 * <p>
 * Same day counting as Sakila's {@code get_customer_balance}, but per rental and capped. That
 * function sums every rental of the customer into a DECIMAL(5,2), so it fails with "Out of
 * range value" as soon as one of the 2005 rentals in the sample data is returned.
 */
@Component
public class LateFeePolicy {

    private static final BigDecimal FEE_PER_DAY = BigDecimal.ONE;

    public LocalDate dueDate(final Rental rental) {
        return rental.getRentalDate().toLocalDate().plusDays(film(rental).getRentalDuration());
    }

    /**
     * @param today used while the DVD is still out; a returned one stops counting on its return date
     */
    public long daysLate(final Rental rental, final LocalDate today) {
        LocalDate end = rental.getReturnDate() == null ? today : rental.getReturnDate().toLocalDate();
        return Math.max(0, ChronoUnit.DAYS.between(dueDate(rental), end));
    }

    public BigDecimal fee(final Rental rental, final LocalDate today) {
        return FEE_PER_DAY.multiply(BigDecimal.valueOf(daysLate(rental, today)))
                .min(film(rental).getReplacementCost())
                .setScale(2);
    }

    private static Film film(final Rental rental) {
        return rental.getInventory().getFilm();
    }
}
