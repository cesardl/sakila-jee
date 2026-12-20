package org.sanmarcux.samples.sakila;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Rows of its own for each test, so they can rent, race and run late without depending on
 * what another test did to the shared container.
 */
public class RentalFixtures {

    /** Login and store of the staff member the tests act as; see auth-fixture.sql. */
    public static final String STAFF = "cesar";
    public static final int STORE = 2;

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    private final JdbcTemplate jdbc;

    public RentalFixtures(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** A film that costs 2.99 for 3 days and 19.99 to replace. */
    public int film() {
        return insert("insert into film (title, language_id, rental_duration, rental_rate, replacement_cost) "
                + "values (?, 1, 3, 2.99, 19.99)", "FIXTURE FILM " + SEQUENCE.incrementAndGet());
    }

    public int copy(int filmId) {
        return insert("insert into inventory (film_id, store_id) values (?, ?)", filmId, STORE);
    }

    public int customer() {
        return insert("insert into customer (store_id, first_name, last_name, address_id, active) "
                + "values (2, 'FIXTURE', ?, 5, 1)", "CUSTOMER " + SEQUENCE.incrementAndGet());
    }

    public int openRental(int inventoryId, int customerId, int daysAgo) {
        int rentalId = insert("insert into rental (rental_date, inventory_id, customer_id, staff_id) values (now(), ?, ?, 1)",
                inventoryId, customerId);
        // The insert trigger forces NOW(), so only an update can move it to the past.
        jdbc.update("update rental set rental_date = now() - interval ? day where rental_id = ?", daysAgo, rentalId);
        return rentalId;
    }

    public int count(String from, Object... args) {
        return jdbc.queryForObject("select count(*) from " + from, Integer.class, args);
    }

    private int insert(String sql, Object... args) {
        return jdbc.execute((java.sql.Connection connection) -> {
            try (var statement = connection.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
                for (int i = 0; i < args.length; i++) {
                    statement.setObject(i + 1, args[i]);
                }
                statement.executeUpdate();
                try (var keys = statement.getGeneratedKeys()) {
                    keys.next();
                    return keys.getInt(1);
                }
            }
        });
    }
}
