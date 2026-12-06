# Project Context

## Identity and scope

This is an independent learning CMS backend refactored from the owner's clone of
`vcb-tpp-service`. The Human explicitly authorized direct changes, MySQL, local
registration/login, account self-service, user CRUD and role/permission administration.
Old banking/TPP business modules and deployment wiring are outside the active project.
The Angular CMS frontend is not implemented here.

## Technology and runtime

- Java 21, Spring Boot 3.4.5, Gradle 8.13 wrapper; standalone `cms-service` build.
- Spring MVC, Jakarta Validation, Spring Security with method authorization.
- Spring Data JPA/Hibernate, MySQL 8.4, Flyway 11.11.0 MySQL migrations.
- BCrypt password hashing, JJWT 0.12.6, Lombok, Springdoc OpenAPI, Actuator health.
- JUnit 5, Mockito, Spring Boot/MockMvc, Testcontainers with real MySQL.
- No common-platform sibling, Oracle, Redis, external identity provider or gateway required.

Main class: `com.savyint.ob.tpp.BackofficeApplication`.
Executable JAR: `build/libs/cms-service.jar`.
Source packages: `auth`, `user`, `role`, `security`, `common`, `config` under the root namespace.
Each feature keeps DTO/controller/service/repository/entity close together.

## Entry points and configuration

HTTP paths are `/api/v1/auth`, `/api/v1/account`, `/api/v1/users`, `/api/v1/roles`.
Full methods, permission mappings and request examples are maintained in `README.md`.
Default HTTP port 8080; Swagger `/swagger-ui/index.html`, OpenAPI `/v3/api-docs`.
Default Angular CORS origin `http://localhost:4200`; override `CORS_ALLOWED_ORIGINS`.
Public health `/actuator/health` exposes no details.

`application.yml` imports optional local `.env` as Java properties.
`DB_PASSWORD` and `JWT_SECRET` have no secret defaults. Optional `DB_URL`, `DB_USERNAME`,
`SERVER_PORT` and `CMS_ADMIN_*` configure local runtime/bootstrap.
`scripts/Initialize-Local.ps1` generates random DB/JWT secrets without overwriting an
existing `.env`; by default CMS_ADMIN settings remain blank. Supplying both admin
script parameters generates custom bootstrap credentials. `.env.example` has empty placeholders.
Blank CMS_ADMIN settings enable a public local-learning admin; see README for login
and ARCHITECTURE for bootstrap behavior.
Docker Compose supplies only local MySQL, bound to loopback port 3307 and a named volume.
Dockerfile runs the built JAR with Java 21 as user 1001.

## Build and study

On Windows: `.\gradlew.bat test`, `.\gradlew.bat build`, `.\gradlew.bat bootRun`.
Docker is required for integration tests; no local MySQL or company credentials are used by tests.
See `docs/LEARNING_GUIDE.md` for progressive Java/Spring/SQL/security exercises.
See `ARCHITECTURE.md` for runtime flow, `DOMAIN_GLOSSARY.md` for invariants,
`CURRENT_STATE.md` for verification/limitations, `CODING_RULES.md` for implementation conventions.
