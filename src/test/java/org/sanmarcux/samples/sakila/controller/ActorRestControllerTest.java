package org.sanmarcux.samples.sakila.controller;

import org.junit.jupiter.api.Test;
import org.sanmarcux.samples.sakila.AbstractIntegrationTest;
import org.sanmarcux.samples.sakila.SakilaApplication;
import org.sanmarcux.samples.sakila.dto.ActorDTO;
import org.sanmarcux.samples.sakila.dto.FilmDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Created on 22/04/2018.
 *
 * @author Cesardl
 */
@SpringBootTest(classes = SakilaApplication.class)
@AutoConfigureMockMvc
@WithMockUser // these assert resource behaviour, not authentication; see AuthRestControllerTest
public class ActorRestControllerTest extends AbstractIntegrationTest {

    private final String actorId = "100";
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JsonMapper mapper;

    @Test
    public void readActors() throws Exception {
        mockMvc.perform(get("/actors?size=2"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaTypes.HAL_JSON))
                .andExpect(jsonPath("$._embedded.actors", hasSize(2)))
                .andExpect(jsonPath("$._embedded.actors[0].actorId", is(1)))
                .andExpect(jsonPath("$._embedded.actors[0].firstName", is("PENELOPE")))
                .andExpect(jsonPath("$._embedded.actors[0].lastName", is("GUINESS")))
                .andExpect(jsonPath("$._embedded.actors[1].actorId", is(2)))
                .andExpect(jsonPath("$._embedded.actors[1].firstName", is("NICK")))
                .andExpect(jsonPath("$._embedded.actors[1].lastName", is("WAHLBERG")))
                .andExpect(jsonPath("$._embedded.actors[0]._links.self.href", endsWith("/actors/1")))
                .andExpect(jsonPath("$.page.size", is(2)))
                .andExpect(jsonPath("$._links.next.href", containsString("page=1&size=2")));
    }

    @Test
    public void readActor() throws Exception {
        mockMvc.perform(get("/actors/1"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaTypes.HAL_JSON))
                .andExpect(jsonPath("$.firstName", is("PENELOPE")))
                .andExpect(jsonPath("$._links.self.href", endsWith("/actors/1")))
                .andExpect(jsonPath("$._links.actors.href", endsWith("/actors")))
                .andExpect(jsonPath("$._links.films.href", endsWith("/actors/1/films")));
    }

    @Test
    public void actorNotFound() throws Exception {
        mockMvc.perform(get("/actors/1002"))
                .andExpect(status().isNotFound());
    }

    /**
     * Creating an actor had no test of its own -- it was only ever exercised as a side
     * effect of the PATCH test. It also never sets last_update, which MySQL 5.7 quietly
     * filled in and MySQL 8 rejects, so this is the case that broke against a real 8.0
     * server while the 5.7 test container stayed green.
     */
    @Test
    public void createActor() throws Exception {
        ActorDTO payload = new ActorDTO();
        payload.setFirstName("CREATED");
        payload.setLastName("BYTEST");

        String location = this.mockMvc.perform(post("/actors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.actorId", notNullValue()))
                .andExpect(jsonPath("$._links.self.href", matchesPattern(".*/actors/\\d+")))
                .andReturn().getResponse().getHeader("Location");

        this.mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName", is("CREATED")))
                .andExpect(jsonPath("$.lastName", is("BYTEST")));

        this.mockMvc.perform(delete(location)).andExpect(status().isNoContent());
    }

    @Test
    public void readSingleFilm() throws Exception {
        mockMvc.perform(get("/actors/1/films/1"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaTypes.HAL_JSON))
                .andExpect(jsonPath("$.filmId", is(1)))
                .andExpect(jsonPath("$.title", is("ACADEMY DINOSAUR")))
                .andExpect(jsonPath("$.releaseYear", is(2006)))
                // language was silently null here until the Film -> FilmDTO post-converter
                // was added; only the paged /films endpoint populated it.
                .andExpect(jsonPath("$.language.name", is("English")))
                .andExpect(jsonPath("$._links.self.href", endsWith("/films/1")))
                .andExpect(jsonPath("$._links.self.href", not(containsString("/actors/"))));
    }

    @Test
    public void actorDoNotParticipateInFilm() throws Exception {
        mockMvc.perform(get("/actors/" + actorId + "/films/10"))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void readFilms() throws Exception {
        mockMvc.perform(get("/actors/" + actorId + "/films"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaTypes.HAL_JSON))
                .andExpect(jsonPath("$._embedded.films", hasSize(24)))
                .andExpect(jsonPath("$._embedded.films[0].language.name", is("English")))
                .andExpect(jsonPath("$._embedded.films[0]._links.self.href", containsString("/films/")))
                .andExpect(jsonPath("$._links.self.href", endsWith("/actors/" + actorId + "/films")))
                .andExpect(jsonPath("$._links.actor.href", endsWith("/actors/" + actorId)));
    }

    @Test
    public void filmsOfUnknownActor() throws Exception {
        mockMvc.perform(get("/actors/1002/films")).andExpect(status().isNotFound());
    }

    @Test
    public void createActorParticipationInFilm() throws Exception {
        this.mockMvc.perform(put("/actors/" + actorId + "/films/3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(new FilmDTO())))
                .andExpect(status().isOk());

        this.mockMvc.perform(delete("/actors/" + actorId + "/films/3"))
                .andExpect(status().isNoContent());
    }

    /**
     * PATCH is a partial update. modify() used to map the payload onto a brand new Actor,
     * so any field the caller left out was nulled -- which wiped last_name and then failed
     * outright on the NOT NULL last_update. Creates and removes its own row so the shared
     * fixture actors keep their names.
     */
    @Test
    public void partialUpdateKeepsOmittedFields() throws Exception {
        ActorDTO payload = new ActorDTO();
        payload.setFirstName("PATCH");
        payload.setLastName("SUBJECT");

        String location = this.mockMvc.perform(post("/actors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");

        this.mockMvc.perform(patch(location)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"PATCHED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName", is("PATCHED")))
                .andExpect(jsonPath("$._links.self.href", is(location)))
                .andExpect(jsonPath("$.lastName", is("SUBJECT")));

        this.mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName", is("SUBJECT")));

        this.mockMvc.perform(delete(location)).andExpect(status().isNoContent());
    }
}
