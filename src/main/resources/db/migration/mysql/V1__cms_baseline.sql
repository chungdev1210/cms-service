CREATE TABLE cms_roles (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    system_role BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE cms_role_permissions (
    role_id VARCHAR(36) NOT NULL,
    permission VARCHAR(50) NOT NULL,
    PRIMARY KEY (role_id, permission),
    CONSTRAINT fk_permission_role FOREIGN KEY (role_id) REFERENCES cms_roles(id)
);

CREATE TABLE cms_users (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    email VARCHAR(254) NOT NULL UNIQUE,
    full_name VARCHAR(100) NOT NULL,
    phone VARCHAR(30),
    address VARCHAR(500),
    password_hash VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    password_version BIGINT NOT NULL DEFAULT 0,
    failed_login_attempts INT NOT NULL DEFAULT 0,
    locked_until DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_user_status CHECK (status IN ('ACTIVE', 'LOCKED', 'DELETED'))
);

CREATE TABLE cms_user_roles (
    user_id VARCHAR(36) NOT NULL,
    role_id VARCHAR(36) NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_membership_user FOREIGN KEY (user_id) REFERENCES cms_users(id),
    CONSTRAINT fk_membership_role FOREIGN KEY (role_id) REFERENCES cms_roles(id),
    INDEX idx_membership_role (role_id)
);

CREATE TABLE cms_auth_sessions (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    refresh_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at DATETIME(6) NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    password_version BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_session_user FOREIGN KEY (user_id) REFERENCES cms_users(id),
    INDEX idx_session_user (user_id),
    INDEX idx_session_expiry (expires_at)
);

INSERT INTO cms_roles (id, code, name, description, system_role, created_at, updated_at) VALUES
('00000000-0000-0000-0000-000000000001', 'ADMIN', 'Administrator', 'Full CMS administration', TRUE, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('00000000-0000-0000-0000-000000000002', 'MEMBER', 'Member', 'Account self-service only', TRUE, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6));

INSERT INTO cms_role_permissions (role_id, permission) VALUES
('00000000-0000-0000-0000-000000000001', 'USER_VIEW'),
('00000000-0000-0000-0000-000000000001', 'USER_CREATE'),
('00000000-0000-0000-0000-000000000001', 'USER_UPDATE'),
('00000000-0000-0000-0000-000000000001', 'USER_DELETE'),
('00000000-0000-0000-0000-000000000001', 'USER_ROLE_ASSIGN'),
('00000000-0000-0000-0000-000000000001', 'ROLE_VIEW'),
('00000000-0000-0000-0000-000000000001', 'ROLE_CREATE'),
('00000000-0000-0000-0000-000000000001', 'ROLE_UPDATE'),
('00000000-0000-0000-0000-000000000001', 'ROLE_DELETE');
