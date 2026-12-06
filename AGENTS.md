# Repository Agent Guide

Applies to this entire repository. This is the owner's independent learning clone,
now a local CMS backend, not the original banking/TPP production service.

## Mandatory context-first workflow

Before inspecting implementation code, read in this order:

1. `docs/ai/PROJECT_CONTEXT.md`
2. `docs/ai/CURRENT_STATE.md`
3. `docs/ai/ARCHITECTURE.md`
4. `docs/ai/DOMAIN_GLOSSARY.md`
5. `docs/ai/CODING_RULES.md`

Then identify the smallest source area needed. Trace only the relevant controller,
service, repository/entity, security, configuration, migration and tests. Expand
incrementally when context is insufficient. Runtime source, configuration,
migrations and tests take precedence over context prose; correct contradicted context.
Do not invent unimplemented behavior, deployment facts or external requirements.

## Repository boundaries

- Scope: local registration/login/session management, account profile/password,
  user administration, roles and RBAC for an Angular CMS.
- Java 21, Spring Boot 3.4.5, Gradle wrapper, MySQL 8.4, Flyway, JPA.
- Root package remains `com.savyint.ob.tpp`; main class `BackofficeApplication`.
- Build is standalone: no sibling common/Portal projects, Redis, Oracle, Keycloak,
  Kong, S3, external company services or TPP-specific runtime.
- Keep controller → service → repository boundaries within feature packages.
- Flyway owns schema; JPA uses `validate`; `open-in-view` is false.
- MySQL migrations are in `src/main/resources/db/migration/mysql` and target a
  fresh learning database. Original Oracle migration history is outside this runtime.
- Never rewrite a migration that may have been applied. Add a later unused version
  and keep entities/schema aligned. Do not connect to company databases.
- Preserve unrelated Human changes, IDE files, local data and secrets.
- Do not expose or copy `.env`, credentials, tokens or private keys into tests,
  docs, logs, prompts or responses. Never add sensitive source defaults. The explicitly
  authorized public local-learning bootstrap hash is the sole exception; see README
  and docs/ai/ARCHITECTURE.md. Never reuse private credentials for this default.
- The frontend is built separately; do not expand scope to Angular unless requested.

## Change workflow

For nontrivial changes:

1. Read context, identify entry point and trace the required flow.
2. Confirm intended scope before broad structural changes; existing explicit Human
   authorization is sufficient, do not repeatedly ask for the same permission.
3. Make a coherent change using local patterns and add focused behavioral tests.
4. Run the narrowest useful check before broader tests/build.
5. Review the diff for unrelated edits, security, regressions and conventions.
6. Determine whether durable knowledge changed and update only affected context.
7. Verify documentation against implemented behavior, never future plans.
8. Report verification and limitations, including skipped/failed tests.

On Windows use `.\gradlew.bat test`; on Unix `./gradlew test`.
Use `--tests '*TestName'` for a narrower target. Build changes need
`.\gradlew.bat build`. Integration tests require Docker and run real isolated MySQL;
never silently skip them or substitute H2 as proof of MySQL compatibility.

If `.git` is unavailable, state that limitation and compare files/inventory to a
verified backup rather than claiming a reviewed git diff. Never initialize or
overwrite history just to fabricate a clean worktree.

## Mandatory context maintenance

After every code change determine whether future agents need to remember it:

| Durable knowledge | Owning document |
| --- | --- |
| Stack, build/runtime, layout, major API surface | `docs/ai/PROJECT_CONTEXT.md` |
| Implemented capabilities, migration head, limitations, verification | `docs/ai/CURRENT_STATE.md` |
| Boundaries, authentication, authorization, session/persistence flows | `docs/ai/ARCHITECTURE.md` |
| Terms, relationships, statuses, lifecycle constraints | `docs/ai/DOMAIN_GLOSSARY.md` |
| Coding, testing, API, migration/security conventions | `docs/ai/CODING_RULES.md` |
| Repository-wide agent workflow/rules | `AGENTS.md` |

Do not make cosmetic context updates for formatting, private refactors, equivalent
query rewrites, variable renames, log wording or test-only implementation details.
If no durable knowledge changed, explicitly leave `docs/ai` unchanged.

When Human asks to sync context with manual changes, inspect the scoped diff and
changed authoritative files, update only relevant docs/AGENTS, and leave product
source untouched unless requested. Do not combine unrelated changes into one inferred feature.

## Final review

Review the final git diff or backup comparison. Verify all context statements against
source/config/migrations/tests. Remove stale, speculative, duplicated or contradicted
claims; keep facts in their owning document and cross-link instead of duplicating.
Do not record temporary debugging state, secrets, environment-specific credentials or
unimplemented features as current behavior. Confirm unrelated Human work was preserved.
Report actual checks and unresolved limitations before declaring completion.
