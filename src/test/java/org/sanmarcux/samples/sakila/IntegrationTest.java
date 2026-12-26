package org.sanmarcux.samples.sakila;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.context.ImportTestcontainers;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.MountableFile;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Runs a test against the whole application and a real Sakila database.
 * <p>
 * Every run gets a throwaway MySQL container seeded from {@code database-model/}, so tests
 * never touch -- or drift -- the local development database. Nothing is rolled back between
 * tests: the ones for concurrent rentals need several real transactions.
 *
 * @author Cesardl
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@AutoConfigureMockMvc
@ImportTestcontainers(IntegrationTest.Containers.class)
public @interface IntegrationTest {

    /**
     * A static field rather than a {@code @Bean}. Spring caches a separate application context per
     * distinct test configuration, and a container bean would be created once per context --
     * reloading the 3.4MB dump each time. This way every context shares one container.
     */
    interface Containers {

        // The same version as the dev server and compose.yaml. This is the one piece of the setup
        // that is NOT free to vary: 8.0.2 flipped explicit_defaults_for_timestamp from 0 to 1,
        // so a TIMESTAMP NOT NULL column that 5.7 quietly filled from CURRENT_TIMESTAMP now
        // rejects an explicit NULL. Running these tests on 5.7 hid exactly that bug.
        @ServiceConnection
        MySQLContainer MYSQL = new MySQLContainer("mysql:9.7.4.1")
                .withDatabaseName("sakila")
                // Same server flags and timezone as the docker line in CLAUDE.md. Connector/J
                // converts TIMESTAMP columns through the connection zone, so tests and local
                // development have to agree or a timestamp bug only shows up in one of them.
                // The schema creates stored functions and triggers, hence
                // log_bin_trust_function_creators. As in compose.yaml, the server refuses a
                // connection without TLS, so no test passes over a plain one.
                .withEnv("TZ", "America/Lima")
                .withCommand(
                        "--character-set-server=utf8mb4",
                        "--collation-server=utf8mb4_unicode_ci",
                        "--log_bin_trust_function_creators=1",
                        "--require_secure_transport=ON")
                .withUrlParam("sslMode", "REQUIRED")
                .withUrlParam("serverTimezone", "America/Lima")
                // The MySQL image runs /docker-entrypoint-initdb.d/*.sql in ALPHABETICAL order,
                // and the natural filenames sort wrong (schema would run last). Hence prefixes.
                .withCopyFileToContainer(
                        MountableFile.forHostPath("database-model/sakila-schema.sql"),
                        "/docker-entrypoint-initdb.d/01-schema.sql")
                .withCopyFileToContainer(
                        MountableFile.forHostPath("database-model/sakila-data.sql"),
                        "/docker-entrypoint-initdb.d/02-data.sql")
                .withCopyFileToContainer(
                        MountableFile.forHostPath("database-model/auth-fixture.sql"),
                        "/docker-entrypoint-initdb.d/03-auth-fixture.sql")
                .withCopyFileToContainer(
                        MountableFile.forHostPath("database-model/reservation.sql"),
                        "/docker-entrypoint-initdb.d/04-reservation.sql");
    }
}
