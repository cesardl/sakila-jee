# Sakila Sample Application

[![Build](https://github.com/cesardl/sakila-jee/actions/workflows/build.yml/badge.svg)](https://github.com/cesardl/sakila-jee/actions/workflows/build.yml)
[![Quality Gate](https://sonarcloud.io/api/project_badges/measure?project=org.sanmarcux.samples.sakila.backend&metric=alert_status)](https://sonarcloud.io/dashboard?id=org.sanmarcux.samples.sakila.backend)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=org.sanmarcux.samples.sakila.backend&metric=coverage)](https://sonarcloud.io/component_measures?id=org.sanmarcux.samples.sakila.backend&metric=coverage)

Demo with Spring Boot and Sakila sample database from MySQL.

REST API secured with JWT bearer tokens, authenticating against the Sakila `staff` table. Only staff
can use it: a customer rents through a staff member at the counter. Customers renting on their own is
planned for later.

## Requirements

- JDK 21
- Maven
- Docker (for the database, and for the tests)

## Database

The app runs on MySQL 9.7 (LTS), the version the tests use. Do not go below 8: 5.7 quietly accepts
writes that newer versions reject. The port and passwords below are examples.

```
docker run --name sakila-db -p 3314:3306 --restart on-failure -e MYSQL_DATABASE=sakila -e MYSQL_ROOT_PASSWORD=rootroot -e TZ='America/Lima' -d mysql:9.7.4.1 --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci --log_bin_trust_function_creators=1
```

```
docker exec -u 0 -it sakila-db bash
```

Load the scripts from `database-model/` **in this order**:

| Order | File | Purpose |
|---|---|---|
| 1 | `sakila-schema.sql` | Schema, views, triggers, stored routines (vendored from Oracle) |
| 2 | `sakila-data.sql` | Full sample data (vendored from Oracle) |
| 3 | `auth-fixture.sql` | Widens `staff.password`, adds a unique username index, seeds logins |
| 4 | `reservation.sql` | Adds the `reservation` table used to rent a DVD |

Then create the application account with the snippet at the top of `database-model/queries.sql`.
Choose its password there and put the same one in a file called `local.properties` in the project
folder. Git ignores that file, and the app reads it when it starts:

```properties
spring.datasource.password=...
```

The app only connects over SSL (`sslMode=REQUIRED` in the JDBC URL). There is nothing to set up: MySQL
creates its own certificate the first time it starts.

## Running

The JWT signing key is read from the environment and has no default, so the app will not
start without it:

```bash
export JWT_SECRET=$(openssl rand -base64 48)
mvn spring-boot:run
```

API on `8181`, actuator on `8182`. The actuator listens only on the host in
`management.server.address`; on another machine, set it to `127.0.0.1`.

### Running the "prod" stack

`compose.yaml` runs the packaged API with its own database, next to the development setup.
It needs Docker only, no JDK or Maven.

```bash
cp .env.example .env            # first time only: fill in the three values
docker compose up -d --build --wait
```

After a code change, build first and then start. `up --build` alone has been seen to build the
new image and leave the old container running:

```bash
docker compose build
docker compose up -d --wait
```

API on `8281`, actuator health on `8283` and Grafana on `3000`, all three open to this computer only.
Other devices use HTTPS, through an Nginx gateway kept outside this repository:

| | Address |
|---|---|
| API and Swagger UI | `https://sakila.lab.cesardl.dev` |
| Grafana | `https://sakila-monitor.lab.cesardl.dev` |

Both names only work inside a private Tailscale network. Any other proxy works too, as long as it sends
`Host` and `X-Forwarded-Proto`.

The database has no published port, so only the API can reach it. To run a query yourself:

```bash
docker compose exec db mysql -usakila -p sakila
```

`docker compose down` stops it and keeps the data. `docker compose down -v` **erases the data**,
and the next start loads the sample database again. The scripts in `database-model/` and the
database passwords in `.env` are only read on that first load.

It is "prod-like", not production: no backups, and it keeps the fixture logins below.

### Authenticating

```bash
curl -X POST localhost:8181/api/v1/auth/token \
  -H 'Content-Type: application/json' \
  -d '{"username":"cesar","password":"cesar"}'
```

```json
{ "accessToken": "eyJ0eXAiOiJKV1Qi...", "tokenType": "Bearer", "expiresIn": 1800 }
```

```bash
curl localhost:8181/api/v1/actors -H "Authorization: Bearer $TOKEN"
```

Every path of the API starts with `/api/v1`. Every endpoint except `POST /api/v1/auth/token` requires a valid token.

Development fixture logins (from `auth-fixture.sql`, local use only):

| Username | Password |
|---|---|
| `Mike` | `12345` |
| `claude` | `claude` |
| `cesar` | `cesar` |

`Jon` also exists in the sample data but has a `NULL` password and therefore cannot log in.

### API docs (Swagger)

| | Dev app | "Prod" stack |
|---|---|---|
| Swagger UI | `http://localhost:8181/swagger-ui.html` | `http://localhost:8281/swagger-ui.html` |
| OpenAPI spec | `/v3/api-docs` (JSON) or `/v3/api-docs.yaml` | same paths on `8281` |

The docs open without a login; the calls they describe still need a token. In Swagger UI:

1. Open **Auth → POST /api/v1/auth/token**, choose *Try it out*, send a fixture login and copy `accessToken`.
2. Click **Authorize**, paste the token and confirm. It lasts 30 minutes.
3. Every other operation now runs as that staff member. The rental flow reads top to bottom:
   Films, then Reservations, then Rentals.

### Monitor

Logs, traces and metrics go to a Grafana container, so there is no need to read the Docker console.
It is part of the "prod" stack. For the dev app alone, start just that one:

```bash
docker compose up -d --wait monitor
```

Open `http://localhost:3000`, no login needed. The dev app appears as `sakila-dev` and the "prod"
stack as `sakila-prod`. It opens on **Sakila requests**, one row per request:

| To see | Do this |
|---|---|
| What one staff member did | Type the name in **Staff user** |
| Every log line of one request | Click its trace id, then **Show only this request** |
| The request you just sent from Postman or IntelliJ | Paste its `X-Trace-Id` response header into **Trace id** |
| Anything else | **Explore → Loki** |

Each console line starts the same way: `[cesar 440490928bc0420822e7804e3acc3b12]`, the staff member
and the trace id.

The dev app logs every SQL statement. For the "prod" stack, set `LOGGING_LEVEL_SQL` to `debug` in
`compose.yaml`.

Anyone who can open Grafana can read the logs, which is why port 3000 is open to this computer only.

## Tests

```bash
mvn clean verify
```

Tests start a throwaway `mysql:9.7.4.1` container seeded from `database-model/`, so they
never touch the local development database and cannot drift. Docker must be running; no
other setup is required.

GitHub Actions runs the same command on every pull request and sends the coverage to
[SonarQube Cloud](https://sonarcloud.io/project/overview?id=org.sanmarcux.samples.sakila.backend).

## Inspiration

- [Building REST services with Spring](https://spring.io/guides/tutorials/rest)
