# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Spring Boot 4 / Java 21 REST backend over the MySQL "Sakila" sample database (films, actors, customers, rentals, etc.). It's a demo/portfolio app (`org.sanmarcux.samples.sakila`) exposing HATEOAS-style JSON APIs for a subset of the Sakila schema.

## Database setup

**The one hard requirement is the MySQL version: 9.7 (LTS).** Everything else below — port, database
user, password, container name — is configuration: change it freely, point `spring.datasource.*` at
whatever you used, and the app works. Change the *server version* and something will break, quietly.

Never go below 8: `explicit_defaults_for_timestamp` flipped from `0` to `1` in MySQL 8.0.2. On
5.7 an explicit `NULL` into a `TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP` column was silently
rewritten to the current time; since 8 it is `ERROR 1048: Column ... cannot be null`. That difference
already cost one live bug (`POST /actors`) that the 5.7 test container could not see. The
Testcontainer in `IntegrationTest`, `compose.yaml` and the dev server use the same version for
exactly this reason — change them together.

MySQL opens the data files of the previous LTS only (8.0 → 8.4 → 9.7). To skip one, dump and reload into
a new volume.

Local dev via Docker (port and credentials here are examples, not requirements):

```
docker run --name sakila-db -p 3314:3306 --restart on-failure -e MYSQL_DATABASE=sakila -e MYSQL_ROOT_PASSWORD=rootroot -e TZ='America/Lima' -d mysql:9.7.4.1 --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci --log_bin_trust_function_creators=1
```

Then load the scripts (below) and create the application account from the snippet at the top of
`database-model/queries.sql`. The account is made there rather than through `MYSQL_USER`/
`MYSQL_PASSWORD` because those cannot add `REQUIRE SSL`, and only work on a new server.

**The development password goes in `local.properties`** (project folder, gitignored), which
`application.properties` imports; `SPRING_DATASOURCE_PASSWORD` overrides it. Never put it in a committed file.
Without either, startup fails with `Access denied ... (using password: NO)`. Tests and Compose do not read that file.

**Every connection to the database is encrypted**: `sslMode=REQUIRED` in the three JDBC URLs
(`application.properties`, `compose.yaml`, `IntegrationTest`). The Compose and test servers also run with
`--require_secure_transport=ON`. The dev server may be shared with other projects, so there only the
`sakila` account has `REQUIRE SSL`.
`REQUIRED` does not check the server's certificate; for a database outside this computer, such as RDS,
use `VERIFY_IDENTITY` with its CA certificate.

`TZ` is worth keeping in step with `serverTimezone` in the JDBC URL (`America/Lima` in both here).
Connector/J converts `TIMESTAMP` columns through the connection zone, so a mismatch between the dev
server and the test container makes timestamps differ by the offset in one environment only.

Load `database-model/` scripts **in this order** — `sakila-schema.sql`, then `sakila-data.sql`, then `auth-fixture.sql`, then `reservation.sql`. The first two are vendored from Oracle (own copyright header) — don't edit them; put schema changes in `auth-fixture.sql` or a new script. `sakila.mwb` is the MySQL Workbench model, kept in sync manually.

`auth-fixture.sql` replaced the old `data.sql`, which was a Travis-era minimal extraction whose rows now collide with the full dump.

The committed config points at `jdbc:mysql://localhost:3314/sakila`; app on `8181`, actuator on `8182`. Ports again: config, not contract.
`management.server.address` is `cesardl-desktop`, this desktop's Tailscale name, so the second
station can reach the actuator; use `127.0.0.1` on any other machine.

## "Prod" stack (Docker Compose)

`compose.yaml` runs the packaged API (`8281`, actuator `8283`) and a private MySQL, separate from
the dev database. Settings come from environment variables and a gitignored `.env`;
`application.properties` is not changed for it.

- **A new script in `database-model/` has to be added in three places**: the load order above,
  `IntegrationTest` and `compose.yaml`. An existing `db-data-9` volume will not pick it up.
- **The database health check must use `-h 127.0.0.1`.** While the scripts load, MySQL already
  answers on its socket.
- **Never go back to `useSSL=false`.** The server refuses it, and without that flag a password login
  fails on a freshly started server and works once MySQL has cached it, so it looks random.
- **Keep the same `TZ` on both containers**, or due dates move by a day.
- **Update with `docker compose build`, then `docker compose up -d --wait`.** `up -d --build` alone
  built the new image but kept the old container running (Docker Desktop, containerd image store).
- **Ports are published on `127.0.0.1` only** (API, actuator and Grafana, which has no login). Other
  devices use `https://sakila.lab.cesardl.dev` and `https://sakila-monitor.lab.cesardl.dev`, through the
  Nginx gateway kept outside this repository. Never drop the `127.0.0.1:`.
- **Keep `SERVER_FORWARD_HEADERS_STRATEGY: native`.** Without it the HAL links start with `http://`, and
  Swagger UI's login gets a 403, because its origin looks like another site. It is set in `compose.yaml`
  only: the dev app has no proxy in front.
- The actuator is published without authentication. That is fine while only `/health` is exposed.

## Common commands

```
mvn clean verify              # build + run tests + jacoco coverage report
mvn test                      # run tests only
mvn test -Dtest=FilmRestControllerTest                 # single test class
mvn test -Dtest=FilmRestControllerTest#readFilms       # single test method
mvn spring-boot:run           # run the app locally (needs the DB above)
```

There is no `mvnw` wrapper script at the repo root (only `.mvn/wrapper/`) — use the system `mvn` at `$M2_HOME` (`D:\developer-resources\apache-maven-3.6.3`, local repo `E:\M2_REPO`).

**The shell `JAVA_HOME` points at JDK 11, but this project needs Java 21.** IntelliJ is configured with JDK 21 so it builds there; from a terminal you must set it first, or every build fails on `release 21`:

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
```

Maven 3.6.3 handles Boot 4 fine — no upgrade needed.

Tests are `@SpringBootTest` + `MockMvc` integration tests against a real MySQL (no mocking layer), asserting known fixture rows (e.g. film id 1 = "ACADEMY DINOSAUR", actor 1 = PENELOPE GUINESS — both require the *full* `sakila-data.sql`). The database is supplied by Testcontainers; see below.

## Architecture

Classic layered structure per resource (Film, Customer, Actor, ...), all under `org.sanmarcux.samples.sakila`:

```
controller/  → @RestController, thin — delegates to business layer, does HTTP concerns (status codes, Location header)
business/    → interface + impl/ (e.g. FilmBusiness / impl/FilmBusinessImpl) — orchestration, DTO↔entity mapping, HATEOAS assembly
dao/         → Spring Data JPA repositories, over dao/model/ JPA entities (generated from the Sakila schema)
dto/         → API-facing DTOs, separate from JPA entities
exceptions/  → domain exceptions + @RestControllerAdvice handlers (one advice class per exception, e.g. CustomerNotFoundAdvice)
config/      → security / OAuth2 config, OpenAPI description
```

Key conventions to preserve when touching this code:

- **Every path starts with `/api/v1`**, written in the controller as `@RequestMapping(ApiVersion.V1 + "/films")`.
  It has to be there, not in a global prefix setting: `WebMvcLinkBuilder` builds the links from that
  annotation. This file leaves the prefix out of its examples. For a V2, add new controllers only for
  the resources whose contract changes.
- **Business layer always returns HATEOAS types** (`EntityModel<T>` / `PagedModel<EntityModel<T>>`), not raw DTOs. For a new resource:
  - one `XModelAssembler` in `business/` builds the item links (`self`, collection, related) via `WebMvcLinkBuilder`;
  - a link to an action that takes the login (`Principal`) is the item link plus `.slash("<segment>")`,
    never `methodOn(...).action(id, null)`: SonarCloud reports that `null` as a bug that fails the scan;
  - the business impl has a private `toModel(entity)` (ModelMapper, then assembler) used by every method;
  - lists go through an injected `PagedResourcesAssembler<Entity>`, which adds `first`/`prev`/`next`/`last`. Never return a raw `Page`: its JSON shape is not guaranteed and Spring logs a warning;
  - `@Relation` on the DTO names the list, otherwise it leaks the class name (`customerDTOList`);
  - the controller's `Pageable` carries `@SortDefault("<id>")`, because paging without an ORDER BY may repeat or skip rows.
  - `GET /actors/{id}/films` is an unpaged `CollectionModel` on purpose: one actor has a few dozen films at most.
- **Responses are HAL** (`application/hal+json`): rows in `_embedded.<rel>`, totals in `page`. An empty page is a 200 without `_embedded`, not a 204. `POST` returns 201, `Location` and the created item.
- **More fields, same endpoint: `?detail=simple|full`** (`Detail`). `simple` is the default and never
  changes; `full` only adds fields, which are read-only in the DTO and left out when empty. See
  `GET /actors/{id}`. Link to such an endpoint with `linkTo(Controller.class).slash(id)`: `methodOn` would
  put `?detail=` in the link.
- **A view is mapped as an `@Immutable` entity with its real key**, and its repository extends the bare
  `Repository` with only the reads it needs. See `ActorInfo`, not the generated classes that use every
  column as the key.
- **Writes that can be retried answer 201 the first time and 200 after** (`Saved<T>`), with the same body. Actions on a known resource are `PUT` (`/reservations/{id}/rental`, `/rentals/{id}/return`).
- **Entity ↔ DTO mapping goes through the shared `ModelMapper` bean** (configured in `SakilaApplication` with `STRICT` matching + skip-null), injected into business impls — don't hand-roll mapping code.
- **Read dates and times from the injected `Clock` bean**, never a bare `LocalDate.now()` or
  `LocalDateTime.now()`. It is the JVM's zone on purpose (see `SakilaApplication#clock`), so set
  the zone with `TZ`, not in code. `Instant.now()` has no zone and is fine.
- **"Not found" is a per-entity exception + per-entity `@RestControllerAdvice`** (`XNotFoundException` / `XNotFoundAdvice`), not a single generic handler. `ResourceNotFoundException`/`OperationNotAllowedException` are the two generic exceptions used for cross-cutting cases (e.g. rejecting a payload that sets an ID on create).
- **JPA enum columns use an `AttributeConverter`**, not `@Enumerated` — see `Rating` + `RatingConverter` (maps enum ↔ the short DB code like `"PG-13"`) and `YearConverter`. Mirror this for new enum-backed columns.
- Repositories are plain `JpaRepository` interfaces in `dao/`; custom queries (e.g. `FilmRepository.findAllByActor`) live there, not in the business layer.
- **`last_update` is owned by the database, never by Java.** Every such column in Sakila is
  `TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP`, so all of them map as
  `@Column(..., insertable = false, updatable = false)` and no business code sets them. Leaving one
  insertable makes an omitted value an explicit `NULL`, which MySQL rejects; leaving one updatable
  makes Hibernate write back the stale loaded value and suppress `ON UPDATE`. `customer.create_date`
  is the sole exception — it has no default, so `CustomerBusinessImpl.save()` sets it.
- **Don't substitute static values for payload data.** Resolve what the client sent (see
  `CustomerBusinessImpl.resolveStore`/`resolveAddress`, which 404 on an unknown id) and let
  `@Valid` + `@NotNull` reject what is genuinely required. Boxed types on optional flags:
  `CustomerDTO.active` is a `Boolean` so that "absent" means the column default rather than `false`.

## Renting

Flow: `GET /films?title=` → `GET /films/{id}/availability` → `POST /reservations` →
`PUT /reservations/{id}/rental` → `PUT /rentals/{id}/return`, with `GET /rentals/overdue` for debts.

- **No transaction spans two requests.** The `reservation` row connects them: it holds a copy for 10
  minutes, and expired rows are ignored rather than cleaned up.
- **Lock first, check in a separate statement, under `READ_COMMITTED`.** Under MySQL's default
  `REPEATABLE_READ`, or with the check inside the locking query, a request that waited for a lock can
  still see the data from before the wait. The race tests in `ReservationRestControllerTest` cover it.
- **Lock order is reservation, customer, copy.** Keep it, or two requests can deadlock.
- **Do not call `get_customer_balance`.** It returns `DECIMAL(5,2)` and fails once a 2005 sample rental
  is returned. `LateFeePolicy` charges $1 per day late, capped at the replacement cost.
- **The store and staff member come from the login**, never from the payload. The price comes from the film.
- `rental_date` and `payment_date` are set by insert triggers, hence `@CurrentTimestamp`, which reads
  the value back.
- Broken rules throw `RentalConflictException` → 409 with the reason as the body.

## API docs (springdoc)

Swagger UI at `/swagger-ui.html`, spec at `/v3/api-docs`, generated from the controllers by
springdoc-openapi. The docs paths are open (`GET` only) in `WebSecurityConfiguration`; every
operation still needs the token, except `POST /auth/token`, which opts out with an empty
`@SecurityRequirements`.

For a new endpoint (`ApiDocsTest` fails on the first two, and on a path outside `/api/v1`):

- **`@Operation(summary = ...)` on every handler.**
- **List every response it returns, the success too.** Once a handler declares any `@ApiResponse`,
  springdoc drops its default 200. Errors take `content = @Content`, or they inherit the success schema.
- **The controller names its tag** with `@Tag(name = ...)`; the descriptions and their order (the
  rental flow) live in `OpenApiConfiguration`.
- **A `Pageable` parameter gets `@ParameterObject`**, or it shows as one JSON object.
- **No `ResponseEntity<?>`**: type it, or the docs show an untyped object.

springdoc settings go in `springdoc.properties`, never in `application.properties`: the tests
replace that file with their own, so they would check a different spec. The version shown comes
from the jar's manifest (`spring.application.version`), so it reads `dev` in tests and the IDE.

At startup springdoc warns that the docs are on by default. That is expected. To hide them in the
Compose stack, set `SPRINGDOC_API_DOCS_ENABLED` and `SPRINGDOC_SWAGGER_UI_ENABLED` to `false`.

## Monitoring

The app sends logs, traces and metrics over OpenTelemetry to the `monitor` container
(`grafana/otel-lgtm`: Grafana, Loki, Tempo, Prometheus). One property, `management.opentelemetry.otlp.endpoint`,
covers all three; AWS or another collector only needs a different value.

- **Boot does not send logs by itself.** `logback-spring.xml` declares the appender and
  `ObservabilityConfiguration` hands it the exporter.
- **The appender's version follows Boot's OpenTelemetry version.** Check it when upgrading Boot
  (`opentelemetry-logback.version` in the pom).
- **Log SQL with `logging.level.sql`, not `spring.jpa.show-sql`**, which skips the logger.
- **`RequestLogFilter` writes one line per request** (`PUT /api/v1/reservations/5/rental -> 409 (19 ms)`)
  and returns the trace id in `X-Trace-Id`. The staff user and the trace id are on every line in between,
  so log messages need not repeat them.
- `spring.mvc.log-resolved-exception` logs the reason behind a 4xx. Do not log it again in the advices.
- The dashboard is `monitoring/requests.json`. Edits in Grafana's UI are lost; export them to that file.
- The log line format is in `logback-spring.xml`, because the tests replace `application.properties`.
- Spring Security's own tracing is off: it turned every health check into two traces.
- The API starts and runs without the monitor. Tests send nothing.
- Grafana opens without a login, as Editor and never as Admin. The image's default is Admin for everyone.

## Security

JWT bearer tokens, all wired in `config/WebSecurityConfiguration.java`:

- **Staff only.** The token carries `scope: staff` and the API requires it, so being logged in is not
  enough. Customers renting on their own is planned: give them another scope and open only the paths
  they need. Tests use `@WithMockUser(authorities = "SCOPE_staff")`.
- `POST /auth/token` (`controller/AuthRestController`) authenticates against the `staff` table and returns an HS256 token; every other endpoint requires `Authorization: Bearer <token>`.
- Signing uses Spring Security's own Nimbus support (`spring-boot-starter-security-oauth2-resource-server`) — **no third-party JWT library**. Note the Boot 4 starter rename: `spring-boot-starter-oauth2-resource-server` is deprecated.
- The signing key comes from the `JWT_SECRET` env var via `${jwt.secret}` with **no fallback** — `application.properties` is committed, so a literal default would be a published key. The app won't start without it.
- **No keystore or other private key in the repo.** A 2018 `tomcat.keystore` with a weak password
  was removed after SonarCloud flagged it. If HTTPS is ever needed, put it in a proxy in front of
  the app, or supply the keystore at runtime.
- Passwords use `DelegatingPasswordEncoder` (`{bcrypt}` prefix), so migrating to argon2 later is a rehash-on-login, not a schema migration. `staff.password` is widened to `VARCHAR(255)` by `database-model/auth-fixture.sql`.

Boot 4 / Security 7 gotchas already hit and solved here — don't reintroduce them:

- `DaoAuthenticationProvider` is **constructor-only**; `setUserDetailsService()` no longer exists.
- `NimbusJwtEncoder.withSecretKey(k).algorithm(...)` vs `NimbusJwtDecoder.withSecretKey(k).macAlgorithm(...)` — the builders name it differently.
- **The encoder omits the `typ` header unless you pass an explicit `JwsHeader`**, and the resource-server decoder then rejects the token with *"the given typ value needs to be one of [JWT]"*. `AuthRestController` sets `JwsHeader.with(...).type("JWT")` for this reason.
- CORS lives in the security chain (`http.cors(...)` + `CorsConfigurationSource`). Do **not** re-add a `FilterRegistrationBean` CORS filter or an `OPTIONS permitAll` rule — Spring's `CorsFilter` already short-circuits preflight before authorization.

## Tests

`mvn clean verify` — tests start a throwaway `mysql:9.7.4.1` Testcontainer seeded from `database-model/` (`IntegrationTest`), so they never touch the local dev DB. Docker must be running.

- **A test that needs the database is annotated with `@IntegrationTest`**, which brings Spring, `MockMvc` and the container (`@ServiceConnection` supplies the URL and login). Same style as the Academic Events project.
- The container is a **static field**, not a `@Bean`: Spring caches one context per distinct test configuration, and a bean would reload the 3.4MB dump per context.
- Init scripts run in **alphabetical** order inside the container, hence the numeric prefixes.
- Resource tests use `@WithMockUser`; `AuthRestControllerTest` is the one test exercising real credentials and a real signed token.

## CI

`.github/workflows/build.yml` runs `mvn clean verify` on every pull request and push to `master`, then
sends the analysis and the JaCoCo coverage to SonarQube Cloud. CodeQL runs separately. Still run `mvn clean verify` before pushing.

- **Keep Automatic Analysis off in SonarCloud.** It never runs the tests, so it has no coverage, and the
  workflow's analysis fails while it is on.
- **The job needs `TZ: America/Lima`**, the zone of the test database. Runners use UTC, and there
  `RentalRestControllerTest#readReturnedRental` fails.
- **Sonar settings are in `pom.xml`**; the Maven scanner does not read a `sonar-project.properties`.
  To change the project key, rename it in SonarQube Cloud first, then in the pom.
- `dao/model` is left out of the coverage figure only, so put new logic elsewhere or it will not count.
- Sonar fails a pull request on any new bug or vulnerability, or under 80% coverage on new code.
- The analysis needs the `SONAR_TOKEN` repository secret, and is skipped without it (forks, Dependabot).
