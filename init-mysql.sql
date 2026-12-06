CREATE DATABASE IF NOT EXISTS homehub
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

-- Sostituisci i placeholder localmente prima di eseguire questo script.
-- Nelle password, raddoppia gli apostrofi e i backslash per le stringhe SQL.
CREATE USER IF NOT EXISTS 'homehub_app'@'%' IDENTIFIED BY '<CHANGE_ME_APP_PASSWORD>';
ALTER USER 'homehub_app'@'%' IDENTIFIED BY '<CHANGE_ME_APP_PASSWORD>';

CREATE USER IF NOT EXISTS 'homehub_migrator'@'%' IDENTIFIED BY '<CHANGE_ME_MIGRATION_PASSWORD>';
ALTER USER 'homehub_migrator'@'%' IDENTIFIED BY '<CHANGE_ME_MIGRATION_PASSWORD>';

REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'homehub_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE
    ON homehub.* TO 'homehub_app'@'%';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES
    ON homehub.* TO 'homehub_migrator'@'%';