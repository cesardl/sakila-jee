package org.sanmarcux.samples.sakila;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Swagger UI and the OpenAPI spec. No {@code @WithMockUser}: the docs must open without a
 * login, while the API they describe stays closed.
 */
@IntegrationTest
class ApiDocsTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void docsOpenWithoutALoginWhileTheApiStaysClosed() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title", is("Sakila API")));
        mockMvc.perform(get("/v3/api-docs.yaml")).andExpect(status().isOk());
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/films")).andExpect(status().isUnauthorized());
    }

    @Test
    void everyOperationNeedsTheTokenExceptTheLogin() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.securitySchemes.bearer.scheme", is("bearer")))
                .andExpect(jsonPath("$.components.securitySchemes.bearer.bearerFormat", is("JWT")))
                .andExpect(jsonPath("$.security[0].bearer", is(empty())))
                .andExpect(jsonPath("$.paths['/api/v1/auth/token'].post.security", is(empty())));
    }

    @Test
    void everyPathStartsWithTheVersion() throws Exception {
        String spec = mockMvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
        Map<String, Object> paths = JsonPath.read(spec, "$.paths");

        assertThat(paths.keySet(), everyItem(startsWith("/api/v1/")));
    }

    @Test
    void theLoginIsNeverAParameter() throws Exception {
        // Principal comes from the token. It must not appear as something to fill in.
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/films/{filmId}/availability'].get.parameters[*].name",
                        contains("filmId")))
                .andExpect(jsonPath("$.paths['/api/v1/reservations/{reservationId}/rental'].put.parameters[*].name",
                        contains("reservationId")));
    }

    @Test
    void everyOperationHasASummaryAndASuccessResponse() throws Exception {
        // Guards new endpoints: once one declares a response, springdoc stops adding the 200.
        String spec = mockMvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
        List<Object> operations = JsonPath.read(spec, "$.paths.*.*");
        List<String> summaries = JsonPath.read(spec, "$.paths.*.*.summary");
        List<Map<String, Object>> responses = JsonPath.read(spec, "$.paths.*.*.responses");

        assertThat(summaries, hasSize(operations.size()));
        assertThat(responses, everyItem(anyOf(hasKey("200"), hasKey("201"), hasKey("204"))));
    }

    @Test
    void eachOperationListsOnlyTheErrorsItReturns() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/films'].get.responses['409']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/films'].get.responses['200'].content['application/hal+json']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/films/{filmId}'].get.responses['404'].content").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/reservations/{reservationId}/rental'].put.responses",
                        allOf(hasKey("201"), hasKey("200"), hasKey("404"), hasKey("409"))));
    }

    @Test
    void detailShowsTheTwoValuesItAccepts() throws Exception {
        String detail = "$.paths['/api/v1/actors/{actorId}'].get.parameters[?(@.name == 'detail')].schema";
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(detail + ".enum[*]", contains("simple", "full")))
                .andExpect(jsonPath(detail + ".default", contains("simple")))
                .andExpect(jsonPath("$.components.schemas.ActorDTO.properties.filmsByCategory.readOnly", is(true)));
    }

    @Test
    void pagingShowsAsSeparateFieldsAndTagsFollowTheRentalFlow() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/films'].get.parameters[*].name",
                        containsInAnyOrder("title", "page", "size", "sort")))
                .andExpect(jsonPath("$.tags[*].name",
                        contains("Auth", "Films", "Reservations", "Rentals", "Customers", "Actors")));
    }
}
