package org.sanmarcux.samples.sakila;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.context.ImportTestcontainers;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.Map;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
// "management.port" was the Boot 1.x spelling and silently did nothing. The modern key is
// management.server.port; 0 gives the management context its own random port, matching the
// production topology where actuator is bound separately (127.0.0.1:8182).
@TestPropertySource(properties = {"management.server.port=0"})
@AutoConfigureRestTestClient
@ImportTestcontainers(IntegrationTest.Containers.class)
class SakilaApplicationTests {

    @Value("${local.management.port}")
    private int mgt;

    @Autowired
    private RestTestClient restTestClient;

    @Test
    void shouldReturn500WhenSendingRequestToErrorController() {
        this.restTestClient.get().uri("/error")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody(Map.class);
    }

    @Test
    void shouldReturn200WhenSendingRequestToManagementEndpoint() {
        // Absolute: the client's base URL is the application port, not the management one.
        this.restTestClient.get().uri("http://localhost:" + this.mgt + "/actuator")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.OK)
                .expectBody(Map.class);
    }
}
