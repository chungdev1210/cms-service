# Architecture

## Request and feature boundaries

Single Spring Boot application: HTTP → Spring Security filter chain → DTO validation →
controller method authorization → transactional service → JPA repository/entity →
mapper/DTO → `ApiResponse`. `ApiExceptionHandler` maps domain, validation, conflict and
unexpected errors to JSON without exposing submitted credentials or SQL details.
Pagination uses a stable `PageResponse`, not direct serialization of Spring Page.

`auth` handles login/refresh/logout and session persistence; `user` handles registration,
current-account profile/password and administrative CRUD; `role` owns RBAC/catalog.
`security` owns JWT verification and request identity. `config` owns bootstrap and audit.
Controllers do not return entities. There are no external service integrations.

## Authentication and session lifecycle

Local registration always creates ACTIVE MEMBER without management permissions.
Username/email normalize to lowercase. Login locks the user row, validates BCrypt,
commits failed-login counters even on business authentication failure, and creates a
database session. Five consecutive wrong passwords block new logins for 15 minutes;
expiration permits a fresh attempt, successful login resets the counter.

Access tokens are signed JWTs with issuer, expiration, ACCESS type, user id, session id
and password version. Default access lifetime is 15 minutes. A JWT signing secret must
contain at least 32 UTF-8 bytes; refresh TTL must exceed a positive access TTL.
Refresh tokens are 48 random bytes, URL-safe encoded; only SHA-256 is stored.
Refresh locks the session by hash and rotates that hash, so only one simultaneous
consumer succeeds. Session expiry stays fixed at login time plus 7 days by default.

Every protected request verifies JWT and reloads session/user/roles/permissions inside
a read transaction. It rejects revoked/expired sessions, non-ACTIVE users, mismatched
subject/password versions and invalid tokens. Authorities are current database values,
not JWT permission claims. Stateless HTTP security does not imply database-free tokens.

Logout revokes only the current session. Password change and administrative status
changes increment the user's password version; prior access and refresh tokens remain
invalid after unlocking. These rules affect subsequent identity checks, not requests
already executing. Temporary failed-login cooldown does not revoke existing sessions.

Bearer tokens are returned via JSON, not cookies; CSRF is disabled and CORS does not
allow credentials. No HTTP Basic, form login or generated default Spring user exists.
Only registration/login/refresh POSTs, Swagger/OpenAPI and health are public.
Authentication/authorization errors return JSON 401/403. Other `/api/**` paths require
authentication; management methods additionally use `@PreAuthorize` permission codes.

## Authorization and administrative invariants

RBAC = User → many Roles → set of Permission enum values. Effective permissions are
the union. ADMIN's full permissions are seeded in SQL; no generic role-based bypass
replaces method permission checks. Self-service requires only authentication and
derives the target from `CmsPrincipal`, never a caller-provided user id.

Custom role mutations cannot grant/manage permissions beyond the actor's current set.
Only ADMIN identities may assign ADMIN or administer ADMIN accounts. Nonempty role
assignment during user creation additionally requires USER_ROLE_ASSIGN.
ADMIN and MEMBER are immutable system roles. Role deletion rejects existing user
assignments, including soft-deleted users. Self-delete, self-status-change and self-role
replacement are rejected. Removing the last active administrator is rejected.

All administrative mutations acquire the ADMIN role row lock first, serializing
last-admin and relationship checks; targeted user mutation also locks its user row.
JPA optimistic `version` protects entity updates. New registration does not acquire
the administration lock; database username/email uniqueness resolves competing creates.

## Persistence and initialization

MySQL-only Flyway location `db/migration/mysql`; schema validated by Hibernate, no
automatic DDL or Flyway repair on startup. Fresh CMS schema is independent from the
archived Oracle schema; no Oracle data conversion is implemented.

Five tables: `cms_users`, `cms_roles`, `cms_user_roles`, `cms_role_permissions`,
`cms_auth_sessions`. UUID String identifiers, UTC timestamps, created/updated actors,
and optimistic version live on BaseEntity-backed user/role/session entities.
Join tables enforce pair uniqueness and foreign keys. Audit actors come from the
authenticated username or `system` when no CMS principal exists.

Open-in-view is disabled; mapping lazy relationships happens inside service transactions.
User listing applies Specifications before pagination, escapes LIKE wildcards and
whitelists sort fields; id supplies a deterministic secondary sort.

Migration seeds system roles and permissions, never passwords. With all CMS_ADMIN
settings blank, bootstrap locks administration and creates the default local ADMIN
using a precomputed BCrypt cost-12 hash. Any existing ACTIVE ADMIN makes this branch
a no-op; a reserved default username/email with no active admin fails startup.
This explicit learning default bypasses public registration's 10-character minimum;
API password creation/change rules remain unchanged. Login details live in README.
Explicit bootstrap validates all three CMS_ADMIN settings and creates the initial
ADMIN only when no active admin exists. It refuses to elevate an existing non-admin
and never resets a password. An existing ACTIVE ADMIN with the configured username
makes explicit bootstrap a no-op.
