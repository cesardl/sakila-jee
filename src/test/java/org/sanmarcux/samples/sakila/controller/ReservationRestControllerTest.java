package org.sanmarcux.samples.sakila.controller;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sanmarcux.samples.sakila.IntegrationTest;
import org.sanmarcux.samples.sakila.RentalFixtures;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@IntegrationTest
@WithMockUser(value = RentalFixtures.STAFF, authorities = "SCOPE_staff") // the store comes from the staff member behind the login
class ReservationRestControllerTest {

    private static final int RACERS = 8;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private RentalFixtures fixtures;

    @BeforeEach
    void setUp() {
        fixtures = new RentalFixtures(jdbc);
    }

    @Test
    void fromSearchToReturn() throws Exception {
        int film = fixtures.film();
        int copy = fixtures.copy(film);
        int customer = fixtures.customer();

        mockMvc.perform(get("/api/v1/films/" + film))
                .andExpect(jsonPath("$._links.availability.href", endsWith("/api/v1/films/" + film + "/availability")));
        mockMvc.perform(get("/api/v1/films/" + film + "/availability"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available", is(1)))
                .andExpect(jsonPath("$.storeId", is(RentalFixtures.STORE)))
                .andExpect(jsonPath("$.rentalRate", is(2.99)))
                .andExpect(jsonPath("$.rentalDuration", is(3)))
                .andExpect(jsonPath("$._links.reserve.href", endsWith("/api/v1/reservations")));

        String reservation = mockMvc.perform(reserve(film, customer))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/reservations/\\d+")))
                .andExpect(jsonPath("$.inventoryId", is(copy)))
                .andExpect(jsonPath("$.expiresAt", notNullValue()))
                .andReturn().getResponse().getContentAsString();

        // Held, so nobody else is offered it.
        mockMvc.perform(get("/api/v1/films/" + film + "/availability"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available", is(0)))
                .andExpect(jsonPath("$._links.reserve").doesNotExist());

        String rental = mockMvc.perform(put(JsonPath.<String>read(reservation, "$._links.confirm.href")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/rentals/\\d+")))
                .andExpect(jsonPath("$.inventoryId", is(copy)))
                .andExpect(jsonPath("$.customerId", is(customer)))
                .andExpect(jsonPath("$.rentalDate", notNullValue()))
                .andExpect(jsonPath("$.dueDate", notNullValue()))
                .andReturn().getResponse().getContentAsString();
        int rentalId = JsonPath.read(rental, "$.rentalId");
        assertEquals(1, fixtures.count("payment where rental_id = ? and customer_id = ? and amount = 2.99", rentalId, customer));

        mockMvc.perform(get(JsonPath.<String>read(reservation, "$._links.self.href")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rentalId", is(rentalId)))
                .andExpect(jsonPath("$._links.rental.href", endsWith("/api/v1/rentals/" + rentalId)))
                .andExpect(jsonPath("$._links.confirm").doesNotExist());

        mockMvc.perform(put(JsonPath.<String>read(rental, "$._links.return.href"))).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/films/" + film + "/availability")).andExpect(jsonPath("$.available", is(1)));
    }

    @Test
    void repeatingARequestRepeatsTheAnswer() throws Exception {
        int film = fixtures.film();
        fixtures.copy(film);
        fixtures.copy(film);
        int customer = fixtures.customer();

        String reservation = mockMvc.perform(reserve(film, customer)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        mockMvc.perform(reserve(film, customer)).andExpect(status().isOk()).andExpect(content().string(reservation));

        String confirm = JsonPath.read(reservation, "$._links.confirm.href");
        String rental = mockMvc.perform(put(confirm)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        mockMvc.perform(put(confirm)).andExpect(status().isOk()).andExpect(content().string(rental));

        assertEquals(1, fixtures.count("rental where customer_id = ?", customer));
        assertEquals(1, fixtures.count("payment where customer_id = ?", customer));
    }

    @Test
    void onlyOneCustomerGetsTheLastCopy() throws Exception {
        int film = fixtures.film();
        fixtures.copy(film);
        List<MockHttpServletRequestBuilder> requests = IntStream.range(0, RACERS)
                .mapToObj(i -> reserve(film, fixtures.customer())).toList();

        assertOneWins(race(requests), 409);
    }

    /** With several copies the race is also about which one: the winners must not share it. */
    @Test
    void threeCopiesGoToThreeCustomers() throws Exception {
        int film = fixtures.film();
        IntStream.range(0, 3).forEach(i -> fixtures.copy(film));
        List<MockHttpServletRequestBuilder> requests = IntStream.range(0, RACERS)
                .mapToObj(i -> reserve(film, fixtures.customer())).toList();

        List<Integer> statuses = race(requests);

        assertEquals(3, Collections.frequency(statuses, 201), statuses.toString());
        assertEquals(3, jdbc.queryForObject("select count(distinct inventory_id) from reservation "
                + "join inventory using (inventory_id) where film_id = ?", Integer.class, film));
    }

    @Test
    void aDoubleClickReservesAndChargesOnce() throws Exception {
        int film = fixtures.film();
        IntStream.range(0, RACERS).forEach(i -> fixtures.copy(film));
        int customer = fixtures.customer();

        assertOneWins(race(IntStream.range(0, RACERS).mapToObj(i -> reserve(film, customer)).toList()), 200);

        int reservationId = jdbc.queryForObject("select reservation_id from reservation where customer_id = ?", Integer.class, customer);
        assertOneWins(race(IntStream.range(0, RACERS).mapToObj(i -> confirm(reservationId)).toList()), 200);

        assertEquals(1, fixtures.count("rental where customer_id = ?", customer));
        assertEquals(1, fixtures.count("payment where customer_id = ?", customer));
    }

    @Test
    void anExpiredReservationFreesTheCopyAndCannotBeConfirmed() throws Exception {
        int film = fixtures.film();
        fixtures.copy(film);
        int late = fixtures.customer();
        String reservation = mockMvc.perform(reserve(film, late)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        jdbc.update("update reservation set expires_at = expires_at - interval 11 minute where customer_id = ?", late);

        mockMvc.perform(reserve(film, fixtures.customer())).andExpect(status().isCreated());
        mockMvc.perform(put(JsonPath.<String>read(reservation, "$._links.confirm.href")))
                .andExpect(status().isConflict())
                .andExpect(content().string("The reservation has expired"));

        assertEquals(0, fixtures.count("rental where customer_id = ?", late));
    }

    @Test
    void customersWhoMayNotRent() throws Exception {
        int film = fixtures.film();
        fixtures.copy(film);

        int inactive = fixtures.customer();
        jdbc.update("update customer set active = 0 where customer_id = ?", inactive);
        mockMvc.perform(reserve(film, inactive)).andExpect(status().isConflict())
                .andExpect(content().string("The customer is inactive"));

        // Became overdue between reserving and confirming.
        int overdue = fixtures.customer();
        String reservation = mockMvc.perform(reserve(film, overdue)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        fixtures.openRental(fixtures.copy(fixtures.film()), overdue, 30);
        mockMvc.perform(put(JsonPath.<String>read(reservation, "$._links.confirm.href"))).andExpect(status().isConflict())
                .andExpect(content().string("The customer has overdue DVDs"));
        mockMvc.perform(reserve(film, overdue)).andExpect(status().isConflict());
    }

    @Test
    void rejectsWhatDoesNotExist() throws Exception {
        int film = fixtures.film(); // no copies at all

        mockMvc.perform(reserve(film, fixtures.customer())).andExpect(status().isConflict())
                .andExpect(content().string("Out of stock"));
        mockMvc.perform(reserve(60000, fixtures.customer())).andExpect(status().isNotFound());
        mockMvc.perform(reserve(film, 60000)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/films/60000/availability")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/reservations/999999")).andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/reservations/999999/rental")).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/reservations").contentType(MediaType.APPLICATION_JSON).content("{\"filmId\": 1}"))
                .andExpect(status().isBadRequest());
    }

    // The user goes on the request because @WithMockUser only reaches the test's own thread.
    private static RequestPostProcessor staff() {
        return user(RentalFixtures.STAFF).authorities(new SimpleGrantedAuthority("SCOPE_staff"));
    }

    private static MockHttpServletRequestBuilder reserve(int filmId, int customerId) {
        return post("/api/v1/reservations").with(staff())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"filmId\": " + filmId + ", \"customerId\": " + customerId + "}");
    }

    private static MockHttpServletRequestBuilder confirm(int reservationId) {
        return put("/api/v1/reservations/" + reservationId + "/rental").with(staff());
    }

    private static void assertOneWins(List<Integer> statuses, int everyoneElse) {
        assertEquals(1, Collections.frequency(statuses, 201), statuses.toString());
        assertEquals(RACERS - 1, Collections.frequency(statuses, everyoneElse), statuses.toString());
    }

    /** Sends every request at the same moment and returns the statuses. */
    private List<Integer> race(List<MockHttpServletRequestBuilder> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        try (ExecutorService pool = Executors.newFixedThreadPool(requests.size())) {
            List<Future<Integer>> futures = new ArrayList<>();
            for (MockHttpServletRequestBuilder request : requests) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return mockMvc.perform(request).andReturn().getResponse().getStatus();
                }));
            }
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
            return statuses;
        }
    }
}
