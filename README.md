# turnos-api

API REST para reservar y gestionar turnos (citas) de un negocio de servicios: peluquería, consultorio, etc.
Proyecto del **Bootcamp Backend con Java y Spring (Código Facilito)**. Estado actual: final de
**Persistencia de Datos · Parte 2 (29/10/2026)**: la API accede a la base con **Spring Data JPA**.

## Stack

| | |
|---|---|
| Lenguaje | Java 21 |
| Framework | Spring Boot 4.1 (Spring Framework 7) |
| Persistencia | Spring Data JPA + Hibernate, H2 en archivo (`./data/turnos`), pool HikariCP |
| Validación | Bean Validation (Hibernate Validator) |
| Cliente HTTP | `@HttpExchange` declarativo (+ `RestClient` imperativo de referencia) contra [Nager.Date](https://date.nager.at) |
| Documentación | springdoc-openapi 3 (Swagger UI) |
| Errores | `ProblemDetail` (RFC 9457, `application/problem+json`) |
| Concurrencia | Virtual threads (`spring.threads.virtual.enabled=true`) |
| Build | Maven |

## Requisitos

- JDK 21 o superior
- Maven no hace falta: el proyecto trae Maven Wrapper (`./mvnw`, en Windows `mvnw.cmd`), que descarga Maven 3.9.16 la primera vez
- Acceso a internet para consultar feriados (si la API externa no responde, se permite reservar igual)

## Ejecutar

```bash
./mvnw spring-boot:run   # levanta en http://localhost:8080
./mvnw test              # tests de humo con MockMvc (base en memoria, sin internet)
./mvnw package           # genera target/turnos-api-0.3.0.jar
```

| Recurso | URL |
|---|---|
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| Consola H2 | http://localhost:8080/h2-console (JDBC URL `jdbc:h2:file:./data/turnos`, usuario `sa`, sin clave) |

En la consola se ve el SQL que genera Hibernate (`spring.jpa.show-sql=true`).

## Base de datos

- La tabla la crea `src/main/resources/schema.sql` (`CREATE TABLE IF NOT EXISTS`); Hibernate no toca la estructura (`ddl-auto=none`).
- `data.sql` inserta 3 turnos de ejemplo **solo si la tabla está vacía**. Ambos scripts corren en cada arranque (`spring.sql.init.mode=always`).
- La carpeta `data/` está en `.gitignore`: cada uno tiene su propia base local. Para empezar de cero, con la app detenida: `rm data/turnos.*.db`.
- Los turnos de ejemplo caen el 4 y 5 de marzo de 2030, que son feriados de Carnaval en AR: no se puede reservar ni mover un turno a esas fechas.
- Los tests usan el perfil `test` (`src/test/resources/application-test.properties`): H2 en memoria, así que no tocan `data/`.

## Endpoints

La versión se elige con el header **`API-Version`** (versionado nativo de Spring Framework 7). Sin header se usa la `1.0`.

| Método | URI | Versión | Qué hace |
|---|---|---|---|
| GET | `/api/turnos?estado=&cliente=` | 1.0 | Lista turnos (filtros opcionales y combinables), ordenados por fecha |
| GET | `/api/turnos/{id}` | 1.0 | Obtiene un turno |
| GET | `/api/turnos?estado=&cliente=` | 2.0 | Igual que v1, pero con `fecha` y `hora` separadas |
| GET | `/api/turnos/{id}` | 2.0 | Igual que v1, formato v2 |
| GET | `/api/turnos?page=0&size=20&sort=fechaHora,desc` | 3.0 | Listado paginado (máx. 100 por página) |
| GET | `/api/turnos/agenda?fecha=2030-03-04` | todas | Turnos no cancelados de un día, ordenados por hora |
| POST | `/api/turnos` | todas | Reserva un turno (nace `PENDIENTE`) → `201` + `Location` |
| PUT | `/api/turnos/{id}` | todas | Reemplaza cliente, servicio y fecha (conserva estado) |
| PATCH | `/api/turnos/{id}/cancelar` | todas | Cancela un turno |
| DELETE | `/api/turnos/{id}` | todas | Elimina un turno → `204` |
| GET | `/api/calendario/feriados?anio=2030` | todas | Feriados del país configurado (`turnos.pais`, por defecto `AR`) |
| GET | `/hola?nombre=` · `/hola/hilo` | — | Demo (oculto en Swagger); `/hola/hilo` muestra si el request corre en un hilo virtual |

Ejemplo de alta:

```bash
curl -i -X POST http://localhost:8080/api/turnos \
  -H "Content-Type: application/json" \
  -d '{"cliente":"Ana Pérez","servicio":"Corte de pelo","fechaHora":"2030-03-10T10:30:00"}'

curl -i "http://localhost:8080/api/turnos?page=0&size=2&sort=fechaHora,desc" -H "API-Version: 3.0"
```

Hay más requests en `http/turnos.http` (IntelliJ HTTP Client / VS Code REST Client) y `http/curl.sh`.

### Reglas y errores

| Status | Cuándo | `type` |
|---|---|---|
| 400 | Request inválido: cliente/servicio vacíos o > 100 caracteres, `fechaHora` nula, en el pasado o fuera del horario laboral (lunes a sábado, 9 a 19 hs). Incluye `errores` por campo | `datos-invalidos` |
| 404 | El turno no existe | `turno-no-encontrado` |
| 409 | Ya hay un turno no cancelado en esa misma fecha y hora | `horario-ocupado` |
| 409 | Se intenta cancelar un turno ya cancelado | `turno-ya-cancelado` |
| 422 | La fecha es feriado en el país configurado | `fecha-feriado` |
| 502 | La API de feriados no responde (solo en `/api/calendario`) | `servicio-externo` |

Los `type` son `https://turnos-api.dev/errores/<tipo>`.

## Estructura

```
src/main/java/com/codigofacilito/turnos/
├── controller/   TurnoController (v1/v2/v3), CalendarioController, HolaController
├── service/      TurnoService (reglas de negocio), CalendarioService (feriados + caché en memoria)
├── repository/   TurnoRepository (JpaRepository + consultas derivadas + JPQL)
├── model/        Turno (@Entity), EstadoTurno
├── dto/          TurnoRequest, TurnoV2Response, PaginaResponse
├── client/       FeriadosClient (@HttpExchange), FeriadosRestClient (RestClient), Feriado
├── config/       HttpClientsConfig, OpenApiConfig
├── exception/    GlobalExceptionHandler + excepciones de dominio
└── validation/   @HorarioLaboral (validador propio, aplicado a TurnoRequest.fechaHora)
```

## Novedades respecto de Persistencia 1

- **Solución del ejercicio de Persistencia 1:** `findByEstado` con un `WHERE` en el SQL.
- **Entidad JPA (LC1):** `Turno` deja de ser un record y pasa a ser una clase con `@Entity`, `@Id`, `@GeneratedValue`, `@Column` y `@Enumerated`.
- **JpaRepository (LC1):** `TurnoRepository` es solo una interfaz; Spring Data genera la implementación. Se borró `JdbcTemplateTurnoRepository`.
- **Consultas (LC2):** consultas derivadas del nombre del método (`findByEstado`, `findByClienteContainingIgnoreCase`, `existsByFechaHoraAndEstadoNot`...), ordenamiento con `Sort` y una consulta JPQL con `@Query` para la agenda del día.
- **Paginación (LC3):** `GET /api/turnos` con `API-Version: 3.0` devuelve una página (`page`, `size`, `sort`).
