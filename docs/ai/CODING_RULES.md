# Coding Rules

- Java 21, Spring Boot 3.4.x, Jakarta APIs. Preserve the root namespace.
- Organize by current feature. Keep controllers thin; services own validation/state
  orchestration; repositories own persistence. Avoid extra abstraction without need.
- Constructor injection via Lombok `@RequiredArgsConstructor` and final dependencies.
- Request/response DTO records; Jakarta validation on incoming fields with `@Valid`.
  Never serialize JPA entities or password/session secrets as profile responses.
- Use `ApiResponse`, `PageResponse`, `ApiError`, `ApiException` and central error handling.
  HTTP 400/401/403/404/409 must remain meaningful. Do not expose SQL or rejected secrets.
- Every API method has a meaningful OpenAPI summary. Management routes explicitly
  use `@PreAuthorize`; account self-service derives identity from `CmsPrincipal`.
- Backend authorization is authoritative; frontend guards are presentation only.
  Avoid storing permissions in access JWTs or trusting roleIds from public registration.
- Place transaction boundaries on public service methods. Account for Spring proxy
  self-invocation. Document exceptional rollback semantics such as login counters.
- Administrative mutations lock ADMIN role before a user row; preserve last-admin
  protection and permission-subset checks. Do not silently remove locking guarantees.
- Open-in-view stays false. Map lazy relationships inside service transactions.
  Apply filtering/pagination in SQL; bound page size and whitelist sort fields.
- Use MySQL Flyway SQL with a new later unused version; never edit applied migrations.
  JPA uses validate; align column types, lengths, constraints and entity fields.
- Do not bring back Oracle/Redis/company integrations or common sibling dependencies
  without an explicit new requirement. Baseline seed contains roles/permissions only.
- Hash passwords with configured PasswordEncoder; enforce BCrypt's 72-byte UTF-8
  limit. Store refresh token hashes only. Generate secrets randomly, no source defaults
  except the explicitly authorized public local-learning bootstrap hash (see ARCHITECTURE).
- Keep local `.env` untracked and out of Docker images. Never log passwords, full
  tokens, authorization headers or exception/SQL messages containing submitted values.
- Use shared BaseEntity UUID/audit/version behavior for user/role/session records.
  Keep enum/database/string compatibility deliberate.
- Focus tests on behavioral and security boundaries. Integration tests use actual
  MySQL/Testcontainers, require Docker and must not silently skip or switch to H2.
  Disable MockMvc request/response dumps so failures do not expose credentials.
- Run narrow tests first; build for compilation/dependency/configuration changes.
  Report executed counts, failures, skips and real infrastructure limitations.
- Follow `AGENTS.md`'s context maintenance matrix. Update durable implemented facts,
  not speculative plans or implementation noise. README is the API/run reference;
  `docs/LEARNING_GUIDE.md` explains progressive study exercises.
