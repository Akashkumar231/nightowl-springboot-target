# DevTrack API

DevTrack API is a Spring Boot REST service for managing **projects** and their **tasks**. It is the
target repository for **NightOwl AI**, an autonomous technical-debt remediation platform: a realistic,
layered, tested application that SonarQube can analyse and automated agents can modify safely. A few
methods contain deliberate, harmless maintainability issues, described in
[docs/MAINTAINER_NOTES.md](docs/MAINTAINER_NOTES.md).

## Technology stack

| Area | Choice |
|---|---|
| Language / runtime | Java 17 |
| Framework | Spring Boot 4.2.1 (requires Java 17+) |
| Build | Maven (3.9+ or the included wrapper) |
| Web | Spring Web MVC (`spring-boot-starter-webmvc`) |
| Persistence | Spring Data JPA / Hibernate, H2 (in-memory) |
| Validation | Jakarta Bean Validation |
| Operations | Spring Boot Actuator |
| API docs | springdoc-openapi 3.3.0 (Swagger UI) |
| Tests | JUnit 5, Mockito, AssertJ, Spring Boot Test / MockMvc |
| Quality | JaCoCo 0.8.14, SonarQube (`sonar-maven-plugin`) |

## Architecture

```
com.nightowl.devtrack
├── controller   REST endpoints + OpenAPI annotations (no business logic)
├── service      Business rules, transactions, entity <-> DTO mapping
├── repository   Spring Data JPA repositories
├── entity       JPA entities (Project, Task) and enums (TaskStatus, TaskPriority)
├── dto          Request/response records, uniform ApiErrorResponse
├── exception    Domain exceptions and the @RestControllerAdvice handler
└── config       Clock bean, OpenAPI metadata
```

* Entities are never exposed by the API; controllers accept and return DTO records.
* A `Project` has many `Task`s (cascade + orphan removal); each `Task` belongs to one project.
* Constructor injection everywhere; services are `@Transactional(readOnly = true)` and write methods opt in.

### Business rules

* Project names are unique (case-insensitive); task titles are unique per project (case-insensitive) -> `409`.
* A project end date may not be before its start date -> `422`.
* A newly chosen task due date may not be in the past -> `422` (an already-overdue date may be kept).
* A project with tasks **in progress** cannot be deleted -> `422`. Deleting a project deletes its tasks.
* Task status follows a workflow, otherwise `409`:

| From | Allowed targets |
|---|---|
| `TODO` | `IN_PROGRESS`, `BLOCKED` |
| `IN_PROGRESS` | `TODO`, `COMPLETED`, `BLOCKED` |
| `BLOCKED` | `TODO`, `IN_PROGRESS` |
| `COMPLETED` | `IN_PROGRESS` (re-open) |

`completedAt` is set when a task becomes `COMPLETED` and cleared when it is re-opened.

## Prerequisites

* JDK 17 (`java -version` must report 17)
* Maven 3.9+ (or `mvnw` / `mvnw.cmd`)
* Network access the first time, to download dependencies

## Build

```bash
mvn clean verify   # compile, unit tests, integration tests, JaCoCo report
```

## Run

```bash
mvn spring-boot:run
```

The app listens on <http://localhost:8080> and loads sample data from `src/main/resources/data.sql`
(two projects, three tasks).

| What | URL |
|---|---|
| Swagger UI | <http://localhost:8080/swagger-ui.html> |
| OpenAPI JSON | <http://localhost:8080/v3/api-docs> |
| Health | <http://localhost:8080/actuator/health> |
| H2 console | <http://localhost:8080/h2-console> |

### H2 console

JDBC URL `jdbc:h2:mem:devtrack`, user `sa`, empty password. Intended for local development only and
restricted to localhost (`web-allow-others=false`). The database is in-memory: created from the entities
on startup (`ddl-auto=create-drop`) and discarded on shutdown.

## API endpoints

### Projects

| Method | Path | Description | Success |
|---|---|---|---|
| POST | `/api/projects` | Create a project | 201 |
| GET | `/api/projects` | List projects | 200 |
| GET | `/api/projects/{id}` | Get a project | 200 |
| PUT | `/api/projects/{id}` | Update a project | 200 |
| DELETE | `/api/projects/{id}` | Delete a project and its tasks | 204 |
| GET | `/api/projects/{id}/tasks` | List a project's tasks | 200 |

### Tasks

| Method | Path | Description | Success |
|---|---|---|---|
| POST | `/api/tasks` | Create a task (starts as `TODO`) | 201 |
| GET | `/api/tasks` | List tasks, optional `?status=` filter | 200 |
| GET | `/api/tasks/{id}` | Get a task | 200 |
| PUT | `/api/tasks/{id}` | Update a task | 200 |
| DELETE | `/api/tasks/{id}` | Delete a task | 204 |
| GET | `/api/tasks/project/{projectId}` | List tasks of a project | 200 |
| PATCH | `/api/tasks/{id}/status` | Change status, body `{"status":"IN_PROGRESS"}` | 200 |

### Errors

Every failure returns the same JSON shape:

```json
{
  "timestamp": "2026-12-21T10:15:30",
  "status": 404,
  "error": "Not Found",
  "message": "Project not found with id: 42",
  "path": "/api/projects/42",
  "violations": []
}
```

`400` validation or malformed input (with per-field `violations`), `404` not found, `409` duplicate or
disallowed status transition, `422` business rule violated, `500` unexpected error (generic message).

## Tests

| Phase | Plugin | Pattern | Content |
|---|---|---|---|
| `test` | Surefire | everything except `*IntegrationTest` | Mockito service tests, validation, status transitions, exception handler, mappers |
| `integration-test` | Failsafe | `*IntegrationTest` | MockMvc controller tests on H2, `@DataJpaTest` repository tests, database initialisation, OpenAPI/actuator |

```bash
mvn test                       # unit tests only
mvn verify                     # unit + integration tests + coverage
mvn -Dtest=TaskServiceTest test
```

Integration tests use the `test` profile (`src/test/resources/application-test.properties`): a separate
in-memory database and no sample data.

### Coverage (JaCoCo)

`mvn verify` writes one merged execution file and these reports:

* HTML: `target/site/jacoco/index.html`
* XML (used by SonarQube): `target/site/jacoco/jacoco.xml`

## SonarQube analysis

Project key: `devtrack-api`. Settings live in `pom.xml` (Maven) and `sonar-project.properties`
(standalone scanner).

```bash
# 1. Start a local SonarQube (example)
docker run -d --name sonarqube -p 9000:9000 sonarqube:community

# 2. Create a token (My Account > Security), then analyse with Maven
mvn clean verify org.sonarsource.scanner.maven:sonar-maven-plugin:sonar \
  -Dsonar.host.url=http://localhost:9000 -Dsonar.token=<your-token>
```

Do not commit tokens. With the standalone scanner: run `mvn clean verify`, then
`sonar-scanner -Dsonar.token=<your-token>`.

> `.github/workflows/build.yml` is a SonarCloud template generated for another project key
> (`akashkumar231_yadav`). It was left unchanged; adjust it before using SonarCloud.

## NightOwl exercises

A few isolated methods are intentionally clumsy (but correct and tested). See
[docs/MAINTAINER_NOTES.md](docs/MAINTAINER_NOTES.md).
