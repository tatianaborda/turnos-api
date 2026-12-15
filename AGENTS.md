# AGENTS.md

Guidance for coding agents working in this repository.

## What this is

`turnos-api` is a teaching project for the Código Facilito "Bootcamp Backend con Java y Spring": a REST API for booking appointments ("turnos"). Each commit corresponds to a class/live-coding step ("clase persistencia 2, PAGINADO", etc.). Readability for students matters more than cleverness.

- Java 21, Spring Boot **4.1** (Spring Framework 7), Maven via the wrapper (`./mvnw`, Maven 3.9.16).
- Spring Data JPA + Hibernate on H2 (file DB at `./data/turnos`), HikariCP.
- springdoc-openapi 3.x, Bean Validation, `ProblemDetail` errors, virtual threads.
- External API: Nager.Date public holidays (`https://date.nager.at`).

## Commands

```bash
./mvnw spring-boot:run  # http://localhost:8080, Swagger at /swagger-ui.html, H2 console at /h2-console
./mvnw test             # smoke tests: TurnoControllerTest
./mvnw -Dtest=TurnoControllerTest#turnoInexistenteDevuelve404 test
./mvnw package
```

Always use `./mvnw`, not a system `mvn`.

## Tests

- `@ActiveProfiles("test")` loads `src/test/resources/application-test.properties` on top of the main config: in-memory H2, so tests never touch `data/`. That file is only on the test classpath — `spring-boot:run -Dspring-boot.run.profiles=test` still uses the file DB.
- `FeriadosClient` is replaced with `@MockitoBean`, so tests are offline. Unstubbed it returns an empty list (no holidays); stub it per test for holiday cases. Note `CalendarioService` caches per year for the whole Spring context, so use a distinct year when stubbing.
- Test dates must be in the future and Monday–Saturday 09:00–18:59 (`@Future` + `@HorarioLaboral`). Use 2030+ dates and avoid AR holidays.

## Architecture

Package root: `com.codigofacilito.turnos`. Layered: `controller → service → repository`.

- `TurnoController` — `/api/turnos`. API versioning uses Spring 7 native `version = "x.y"` on mappings, selected by the `API-Version` header (default `1.0`, configured in `application.properties`).
  - v1 returns the `Turno` entity directly; v2 returns `TurnoV2Response` (date and time split); v3 returns `PaginaResponse<TurnoV2Response>` (paginated).
  - Unversioned endpoints (POST, PUT, PATCH `/{id}/cancelar`, DELETE, GET `/agenda`) apply to all versions.
  - A breaking change to a response shape goes in a **new version**, never by editing an existing one.
- `TurnoService` — business rules: no booking on holidays (422), no two non-cancelled turnos at the same `fechaHora` (409), cancelling twice is 409. Picks the derived query matching the filter combination.
- `CalendarioService` — holidays via `FeriadosClient`, cached in a `ConcurrentHashMap` per year. `feriadoEn` is **fail-open**: if the external API fails, booking is allowed.
- `TurnoRepository` — `JpaRepository<Turno, Long>` with derived queries (`Sort` and `Pageable` overloads) and one JPQL `@Query` (`agendaEntre`).
- `FeriadosClient` (`@HttpExchange`, registered via `@ImportHttpServices(group = "feriados")` in `HttpClientsConfig`) is the one in use. `FeriadosRestClient` is kept only to compare the imperative style — don't wire it into services.
- `GlobalExceptionHandler` extends `ResponseEntityExceptionHandler`; maps domain exceptions to `ProblemDetail` with `type = https://turnos-api.dev/errores/<slug>` plus extra properties.

## Database

- Schema lives in `src/main/resources/schema.sql`; `spring.jpa.hibernate.ddl-auto=none`. **Any entity change needs a matching `schema.sql` change.** Since `CREATE TABLE IF NOT EXISTS` won't alter an existing table, delete `data/turnos.*.db` (app stopped) after schema changes.
- `data.sql` seeds only when the table is empty; both scripts run on every startup (`spring.sql.init.mode=always`), so keep them idempotent.
- `spring.jpa.open-in-view=false`: don't rely on lazy loading in controllers.
- `data/` is gitignored; each developer has a local DB.
- Seed turnos are on 2030-03-04/05, which are Carnival holidays in AR (`turnos.pais=AR`): creating or moving a turno onto those dates returns 422. Pick other dates in examples.

## Conventions

- Code, identifiers, comments, messages and docs are in **Spanish** (rioplatense: "probá", "actualizá"). Keep it that way. Error messages returned to clients are Spanish.
- Teaching comments mark what changed per lesson, e.g. `// NUEVO (P2-LC3): ...` or "Solución del ejercicio N". Follow that style when adding lesson content; don't strip existing ones.
- DTOs and value types are `record`s; `Turno` is a JPA entity class (protected no-arg constructor, no setters — mutate via `actualizar()` / `cancelar()`).
- Constructor injection, no Lombok, no field `@Autowired` in main code.
- Request-format validation goes on DTOs (400), including `@HorarioLaboral` on `fechaHora`; business rules go in the service as domain exceptions with a handler in `GlobalExceptionHandler`.
- New endpoints get springdoc annotations (`@Operation`, `@ApiResponse` with `ProblemDetail` schema for errors).
- Keep `OpenApiConfig` version in sync with `pom.xml` `<version>`.
- Spring Boot 4 specifics: web starter is `spring-boot-starter-webmvc`, RestClient needs `spring-boot-starter-restclient`, H2 console is `spring-boot-h2console`, `@AutoConfigureMockMvc` lives in `org.springframework.boot.webmvc.test.autoconfigure`. Don't "fix" these to Boot 3 names.

## Git

- Feature branches are named after tickets (e.g. `MN-81`); `main` is the default branch.
- Commit messages follow the lesson naming used in history (Spanish, short).
