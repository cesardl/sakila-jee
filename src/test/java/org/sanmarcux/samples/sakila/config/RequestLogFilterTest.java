package org.sanmarcux.samples.sakila.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.sanmarcux.samples.sakila.IntegrationTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Two staff members doing the same thing must be easy to tell apart in the logs.
 */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class RequestLogFilterTest {

    private static final SimpleGrantedAuthority STAFF = new SimpleGrantedAuthority("SCOPE_staff");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void everyLineOfARequestNamesItsTraceAndItsUser(CapturedOutput output) throws Exception {
        String first = readFilmAs("Mike");
        String second = readFilmAs("cesar");

        assertThat(first, not(second));
        assertBelongsTo(first, "Mike", output);
        assertBelongsTo(second, "cesar", output);
    }

    @Test
    void aRefusedRequestIsLoggedToo(CapturedOutput output) throws Exception {
        String trace = mockMvc.perform(get("/api/v1/films/1")).andExpect(status().isUnauthorized())
                .andReturn().getResponse().getHeader(RequestLogFilter.TRACE_HEADER);

        assertThat(linesOf(trace, output), hasItem(containsString("GET /api/v1/films/1 -> 401 (")));
    }

    @Test
    void aFailureKeepsItsStackTraceInTheRequest(CapturedOutput output) {
        // Actor 1 has films, so the database refuses. It should be a 409 one day.
        assertThrows(Exception.class, () -> mockMvc.perform(delete("/api/v1/actors/1").with(user("Mike").authorities(STAFF))));

        assertThat(output.getOut().lines().toList(), hasItem(containsString("DELETE /api/v1/actors/1 -> 500 (")));
    }

    private String readFilmAs(String name) throws Exception {
        return mockMvc.perform(get("/api/v1/films/1?x=1").with(user(name).authorities(STAFF))).andExpect(status().isOk())
                .andReturn().getResponse().getHeader(RequestLogFilter.TRACE_HEADER);
    }

    private static void assertBelongsTo(String trace, String name, CapturedOutput output) {
        List<String> lines = linesOf(trace, output);

        assertThat(lines, hasSize(greaterThan(1)));
        assertThat(lines, everyItem(containsString("[" + name + " " + trace + "]")));
        assertThat(lines, hasItem(containsString("GET /api/v1/films/1?x=1 -> 200 (")));
    }

    private static List<String> linesOf(String trace, CapturedOutput output) {
        return output.getOut().lines().filter(line -> line.contains(trace)).toList();
    }
}
