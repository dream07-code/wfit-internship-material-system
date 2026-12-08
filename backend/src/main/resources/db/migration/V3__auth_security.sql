ALTER TABLE sys_user ADD COLUMN failed_login_attempts INT NOT NULL DEFAULT 0;
ALTER TABLE sys_user ADD COLUMN locked_until TIMESTAMP;
