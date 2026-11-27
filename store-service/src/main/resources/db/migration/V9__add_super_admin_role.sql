-- SUPER_ADMIN: the super user of BOOTSTRAP_ADMIN_* (SPEC §5.2). Above ADMIN; only one exists.
ALTER TABLE users DROP CONSTRAINT ck_users_role;
ALTER TABLE users ADD CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'SUPER_ADMIN'));

-- At most one SUPER_ADMIN
CREATE UNIQUE INDEX uq_users_single_super_admin ON users (role) WHERE role = 'SUPER_ADMIN';

-- A database that already ran the old bootstrap has its first admin as ADMIN: it becomes the super
-- user only if it is the ONLY admin (otherwise the seed promotes BOOTSTRAP_ADMIN_EMAIL on the next start)
UPDATE users SET role = 'SUPER_ADMIN', updated_at = now()
WHERE role = 'ADMIN' AND (SELECT count(*) FROM users) = 1;
