ALTER TABLE cms_roles
    ADD COLUMN created_by VARCHAR(50) NOT NULL DEFAULT 'system',
    ADD COLUMN updated_by VARCHAR(50) NOT NULL DEFAULT 'system';
ALTER TABLE cms_users
    ADD COLUMN created_by VARCHAR(50) NOT NULL DEFAULT 'system',
    ADD COLUMN updated_by VARCHAR(50) NOT NULL DEFAULT 'system';
ALTER TABLE cms_auth_sessions
    ADD COLUMN created_by VARCHAR(50) NOT NULL DEFAULT 'system',
    ADD COLUMN updated_by VARCHAR(50) NOT NULL DEFAULT 'system';
