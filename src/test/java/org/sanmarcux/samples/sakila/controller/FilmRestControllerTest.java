package org.sanmarcux.samples.sakila.controller;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.sanmarcux.samples.sakila.AbstractIntegrationTest;
import org.sanmarcux.samples.sakila.SakilaApplication;
import org.sanmarcux.samples.sakila.dao.model.Rating;
import org.sanmarcux.samples.sakila.dto.FilmDTO;
import org.sanmarcux.samples.sakila.dto.LanguageDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Year;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Created on 22/04/2018.
 *
 * @author Cesardl
 */
@SpringBootTest(classes = SakilaApplication.class)
@AutoConfigureMockMvc
@WithMockUser // these assert resource behaviour, not authentication; see AuthRestControllerTest
public class FilmRestControllerTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper mapper;

    @Test
    public void readFilms() throws Exception {
        mockMvc.perform(get("/films?size=3"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaTypes.HAL_JSON))
                .andExpect(jsonPath("$._embedded.films", hasSize(3)))
                .andExpect(jsonPath("$._embedded.films[0].filmId", is(1)))
                .andExpect(jsonPath("$._embedded.films[0].title", is("ACADEMY DINOSAUR")))
                .andExpect(jsonPath("$._embedded.films[0].language.name", is("English")))
                .andExpect(jsonPath("$._embedded.films[1].filmId", is(2)))
                .andExpect(jsonPath("$._embedded.films[1].title", is("ACE GOLDFINGER")))
                .andExpect(jsonPath("$._embedded.films[1].language.name", is("English")))
                .andExpect(jsonPath("$._embedded.films[2].filmId", is(3)))
                .andExpect(jsonPath("$._embedded.films[2].title", is("ADAPTATION HOLES")))
                .andExpect(jsonPath("$._embedded.films[2].language.name", is("English")))
                .andExpect(jsonPath("$._embedded.films[0]._links.self.href", endsWith("/films/1")))
                .andExpect(jsonPath("$.page.size", is(3)))
                .andExpect(jsonPath("$.page.number", is(0)))
                .andExpect(jsonPath("$._links.next.href", containsString("page=1&size=3")))
                .andExpect(jsonPath("$._links.prev").doesNotExist());
    }

    @Test
    public void pageLinksAreNavigableAndKeepTheSort() throws Exception {
        String body = mockMvc.perform(get("/films?size=2&sort=title,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.films[0].title", is("ZORRO ARK")))
                .andReturn().getResponse().getContentAsString();

        mockMvc.perform(get(URI.create(JsonPath.read(body, "$._links.next.href"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.number", is(1)))
                .andExpect(jsonPath("$._embedded.films[0].title", is("ZHIVAGO CORE")))
                .andExpect(jsonPath("$._links.prev.href", containsString("sort=title,desc")));
    }

    /**
     * Past the last page is an empty page, not a 204: the client keeps the totals and the
     * links it needs to find its way back.
     */
    @Test
    public void pagePastTheEndKeepsMetadata() throws Exception {
        mockMvc.perform(get("/films?page=9999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded").doesNotExist())
                .andExpect(jsonPath("$.page.totalElements", greaterThanOrEqualTo(1000)))
                .andExpect(jsonPath("$._links.first.href", containsString("page=0")));
    }

    @Test
    public void searchByTitleIgnoresCaseAndKeepsTheFilterInTheLinks() throws Exception {
        mockMvc.perform(get("/films?title=dino&size=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.films[0].title", containsString("DINO")))
                .andExpect(jsonPath("$.page.totalElements", allOf(greaterThan(1), lessThan(20))))
                .andExpect(jsonPath("$._links.next.href", containsString("title=dino")));

        mockMvc.perform(get("/films?title=no-such-film"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements", is(0)));

        mockMvc.perform(get("/films?sort=nope")).andExpect(status().isBadRequest());
    }

    @Test
    public void filmNotFound() throws Exception {
        mockMvc.perform(get("/films/2000")).andExpect(status().isNotFound());
    }

    /**
     * film_id is SMALLINT UNSIGNED (0-65535) but the entity mapped it as Short, which stops
     * at 32767, so an id above that threw converting the repository's Integer argument into
     * the identifier -- a 500 instead of a 404. 40000 sits in the gap.
     */
    @Test
    public void filmNotFoundAboveShortRange() throws Exception {
        mockMvc.perform(get("/films/40000")).andExpect(status().isNotFound());
        mockMvc.perform(get("/films/65535")).andExpect(status().isNotFound());
    }

    @Test
    public void readFilmData() throws Exception {
        mockMvc.perform(get("/films/1"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaTypes.HAL_JSON))
                .andExpect(jsonPath("$.filmId", is(1)))
                .andExpect(jsonPath("$.title", is("ACADEMY DINOSAUR")))
                .andExpect(jsonPath("$._links.self.href", endsWith("/films/1")))
                .andExpect(jsonPath("$._links.films.href", endsWith("/films")))
                // readFilms above asserted this on the paged endpoint, which populated the
                // language by hand; the single-film path returned null until the shared
                // Film -> FilmDTO post-converter took over.
                .andExpect(jsonPath("$.language.name", is("English")));
    }

    @Test
    public void createFilm() throws Exception {
        this.mockMvc.perform(post("/films")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(buildFilm())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/films/\\d+")))
                .andExpect(jsonPath("$.filmId", notNullValue()))
                .andExpect(jsonPath("$.title", is("Dummy film")))
                .andExpect(jsonPath("$._links.self.href", matchesPattern(".*/films/\\d+")));
    }

    @Test
    public void createFilmWithUnregisteredLanguage() throws Exception {
        FilmDTO film = buildFilm();
        film.getLanguage().setId(100);

        this.mockMvc.perform(post("/films/")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(film))).andExpect(status().isNotFound());
    }

    @Test
    public void createFilmWithSendingFilmId() throws Exception {
        FilmDTO film = buildFilm();
        film.setFilmId(1);

        this.mockMvc.perform(post("/films")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(film))).andExpect(status().isBadRequest());
    }

    private FilmDTO buildFilm() {
        LanguageDTO language = new LanguageDTO();
        language.setId(1);

        FilmDTO film = new FilmDTO();
        film.setTitle("Dummy film");
        film.setDescription("Description of film created by integration test");
        film.setReleaseYear(Year.of(1999));
        film.setLanguage(language);
        film.setRentalRate(BigDecimal.valueOf(1, 12));
        film.setReplacementCost(BigDecimal.valueOf(33, 12));
        film.setRating(Rating.GENERAL_AUDIENCES);
        return film;
    }
}
