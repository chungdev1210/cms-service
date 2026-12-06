# Domain Glossary

| Term | Implemented meaning |
| --- | --- |
| User | Local CMS identity, profile and password hash in `cms_users`; username immutable after creation. |
| ACTIVE | Eligible for login and protected requests, subject to session and login cooldown checks. |
| LOCKED | Admin-disabled account; authentication rejected. Unlocking does not restore old sessions. |
| DELETED | Soft-deleted user, absent from user collection/detail and authentication. Username/email remain reserved. |
| Login cooldown | Five consecutive wrong passwords block new logins for 15 minutes; separate from LOCKED status. |
| Role | Named permission set in `cms_roles`, assigned many-to-many to users. |
| Permission | Code-owned enum: USER_VIEW, USER_CREATE, USER_UPDATE, USER_DELETE, USER_ROLE_ASSIGN, ROLE_VIEW, ROLE_CREATE, ROLE_UPDATE, ROLE_DELETE. |
| ADMIN | Immutable system role with all supported permissions; administrative identity used by extra protection rules. |
| MEMBER | Immutable default role for registration with no management permissions; self-service still available. |
| Effective permissions | Union of permissions from the user's current roles, resolved on each protected request. |
| Role replacement | PUT roles uses the complete replacement set, including an empty set; not an incremental append. |
| Auth session | One login in `cms_auth_sessions`, with fixed expiry, refresh hash, revoked flag and password version. Multiple sessions per user allowed. |
| Access token | Signed ACCESS JWT identifying user/session/password version, default expiry 15 minutes. |
| Refresh token | Random opaque secret, hash-only database persistence, rotated on each refresh; default session lifetime 7 days without sliding extension. |
| Password version | Per-user counter captured in sessions/JWTs; increment invalidates older credentials after password/status changes. |
| Last active admin | Final ACTIVE user assigned ADMIN, protected against deletion, locking or role removal under an administrative lock. |
| Bootstrap admin | First ADMIN created at startup using the local-learning default or explicit CMS_ADMIN overrides; never the first public registrant. See ARCHITECTURE for lifecycle. |
| Profile update | Full PUT of email/name/phone/address; no username, role or status mutation; omitted/null phone/address clears those fields. |

No Portal, branch, organization, consent, gateway or certificate domain remains active here.
