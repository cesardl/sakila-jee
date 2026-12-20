package org.sanmarcux.samples.sakila.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sanmarcux.samples.sakila.AbstractIntegrationTest;
import org.sanmarcux.samples.sakila.RentalFixtures;
import org.sanmarcux.samples.sakila.SakilaApplication;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.hateoas.MediaTypes;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = SakilaApplication.class)
@AutoConfigureMockMvc
@WithMockUser(RentalFixtures.STAFF) // the business layer looks the staff member up by login
public class RentalRestControllerTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private RentalFixtures fixtures;

    @BeforeEach
    public void setUp() {
        fixtures = new RentalFixtures(jdbc);
    }

    /** Rental 1 of the sample data: a 4-day film, back after two days. */
    @Test
    public void readReturnedRental() throws Exception {
        mockMvc.perform(get("/rentals/1"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaTypes.HAL_JSON))
                .andExpect(jsonPath("$.inventoryId", is(367)))
                .andExpect(jsonPath("$.filmTitle", is("BLANKET BEVERLY")))
                .andExpect(jsonPath("$.customerId", is(130)))
                .andExpect(jsonPath("$.customerFirstName", is("CHARLOTTE")))
                .andExpect(jsonPath("$.customerPhone", notNullValue()))
                .andExpect(jsonPath("$.rentalDate", is("2005-05-24T22:53:30")))
                .andExpect(jsonPath("$.daysLate", is(0)))
                .andExpect(jsonPath("$._links.self.href", endsWith("/rentals/1")))
                .andExpect(jsonPath("$._links.return").doesNotExist());
    }

    @Test
    public void unknownRentalIsNotFound() throws Exception {
        mockMvc.perform(get("/rentals/999999")).andExpect(status().isNotFound());
        mockMvc.perform(put("/rentals/999999/return")).andExpect(status().isNotFound());
        mockMvc.perform(get("/rentals/open?inventoryId=999999")).andExpect(status().isNotFound());
    }

    @Test
    public void overdueListIsPagedAndSortedByTitle() throws Exception {
        // First row of the same query in the Sakila manual.
        mockMvc.perform(get("/rentals/overdue?size=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.rentals", hasSize(2)))
                .andExpect(jsonPath("$._embedded.rentals[0].filmTitle", is("ACADEMY DINOSAUR")))
                .andExpect(jsonPath("$._embedded.rentals[0].customerLastName", is("OLVERA")))
                .andExpect(jsonPath("$._embedded.rentals[0].customerPhone", is("62127829280")))
                .andExpect(jsonPath("$._embedded.rentals[0].lateFee", is(20.99)))
                .andExpect(jsonPath("$._embedded.rentals[0]._links.return.href", containsString("/return")))
                .andExpect(jsonPath("$._links.next.href", containsString("page=1")));
    }

    @Test
    public void overdueStartsTheDayAfterTheDueDate() throws Exception {
        int dueToday = fixtures.customer();
        fixtures.openRental(fixtures.copy(fixtures.film()), dueToday, 3);
        int dueYesterday = fixtures.customer();
        fixtures.openRental(fixtures.copy(fixtures.film()), dueYesterday, 4);

        mockMvc.perform(get("/rentals/overdue?customerId=" + dueToday))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements", is(0)));
        mockMvc.perform(get("/rentals/overdue?customerId=" + dueYesterday))
                .andExpect(jsonPath("$.page.totalElements", is(1)))
                .andExpect(jsonPath("$._embedded.rentals[0].daysLate", is(1)))
                .andExpect(jsonPath("$._embedded.rentals[0].lateFee", is(1.0)));
    }

    @Test
    public void returningLateChargesOnceHoweverOftenItIsSent() throws Exception {
        int copy = fixtures.copy(fixtures.film());
        int rentalId = fixtures.openRental(copy, fixtures.customer(), 5);

        mockMvc.perform(get("/rentals/open?inventoryId=" + copy))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rentalId", is(rentalId)));

        String first = mockMvc.perform(put("/rentals/" + rentalId + "/return"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.returnDate", notNullValue()))
                .andExpect(jsonPath("$.daysLate", is(2)))
                .andExpect(jsonPath("$.lateFee", is(2.0)))
                .andExpect(jsonPath("$._links.return").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        mockMvc.perform(put("/rentals/" + rentalId + "/return"))
                .andExpect(status().isOk())
                .andExpect(content().string(first));

        assertEquals(1, fixtures.count("payment where rental_id = ? and amount = 2.00", rentalId));
        assertEquals(1, fixtures.count("payment where rental_id = ?", rentalId));
        mockMvc.perform(get("/rentals/open?inventoryId=" + copy)).andExpect(status().isNotFound());
    }

    @Test
    public void returningOnTimeChargesNothing() throws Exception {
        int rentalId = fixtures.openRental(fixtures.copy(fixtures.film()), fixtures.customer(), 1);

        mockMvc.perform(put("/rentals/" + rentalId + "/return"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lateFee", is(0.0)));

        assertEquals(0, fixtures.count("payment where rental_id = ?", rentalId));
    }

    /** Twenty years late: the official balance function overflows on this one. */
    @Test
    public void returningASampleRentalIsCappedAtTheReplacementCost() throws Exception {
        int rentalId = jdbc.queryForObject("select max(rental_id) from rental where return_date is null and rental_date < '2007-01-01'", Integer.class);

        mockMvc.perform(put("/rentals/" + rentalId + "/return"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.daysLate", greaterThan(7000)));

        assertEquals(1, fixtures.count("payment p join rental r using (rental_id) join inventory i using (inventory_id) "
                + "join film f using (film_id) where rental_id = ? and p.amount = f.replacement_cost", rentalId));
    }
}
