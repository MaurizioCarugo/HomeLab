CREATE DATABASE IF NOT EXISTS homehub
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

-- Sostituisci <CHANGE_ME_PASSWORD> in locale o gestisci credenziali via file/variabili d'ambiente fuori dal repo
CREATE USER IF NOT EXISTS 'homehub_app'@'%' IDENTIFIED BY '<CHANGE_ME_PASSWORD>';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
    ON homehub.* TO 'homehub_app'@'%';

FLUSH PRIVILEGES;