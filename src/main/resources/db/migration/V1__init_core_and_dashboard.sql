SET NAMES utf8mb4;
SET time_zone = '+00:00';

-- ============================================================================
-- 1. CORE: UTENTI, RUOLI, PERMESSI, MODULI E IMPOSTAZIONI
-- ============================================================================

CREATE TABLE users (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    email VARCHAR(190) NULL,
    password_hash VARCHAR(255) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    account_locked BOOLEAN NOT NULL DEFAULT FALSE,
    preferred_timezone VARCHAR(64) NULL,
    preferred_locale VARCHAR(16) NULL,
    theme_preference VARCHAR(32) NULL,
    last_login_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT uq_users_email UNIQUE (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE roles (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(255) NULL,
    system_role BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_roles PRIMARY KEY (id),
    CONSTRAINT uq_roles_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE permissions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    code VARCHAR(80) NOT NULL,
    module_key VARCHAR(64) NULL,
    description VARCHAR(255) NULL,
    CONSTRAINT pk_permissions PRIMARY KEY (id),
    CONSTRAINT uq_permissions_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE user_roles (
    user_id BIGINT UNSIGNED NOT NULL,
    role_id BIGINT UNSIGNED NOT NULL,
    CONSTRAINT pk_user_roles PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE role_permissions (
    role_id BIGINT UNSIGNED NOT NULL,
    permission_id BIGINT UNSIGNED NOT NULL,
    CONSTRAINT pk_role_permissions PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_role_permissions_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE,
    CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permission_id) REFERENCES permissions (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE modules (
    module_key VARCHAR(64) NOT NULL,
    name VARCHAR(100) NOT NULL,
    module_type VARCHAR(32) NOT NULL, -- CORE, NATIVE, INTEGRATION
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    core_module BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_modules PRIMARY KEY (module_key),
    CONSTRAINT chk_modules_type CHECK (module_type IN ('CORE', 'NATIVE', 'INTEGRATION'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE module_settings (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    module_key VARCHAR(64) NOT NULL,
    setting_key VARCHAR(100) NOT NULL,
    setting_value TEXT NULL,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_module_settings PRIMARY KEY (id),
    CONSTRAINT uq_module_settings_key UNIQUE (module_key, setting_key),
    CONSTRAINT fk_module_settings_module FOREIGN KEY (module_key) REFERENCES modules (module_key) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE app_settings (
    setting_key VARCHAR(100) NOT NULL,
    setting_value TEXT NULL,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_app_settings PRIMARY KEY (setting_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================================
-- 2. DASHBOARD PERSONALE E WIDGET
-- ============================================================================

CREATE TABLE user_dashboards (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    name VARCHAR(100) NOT NULL DEFAULT 'Home',
    is_default BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_user_dashboards PRIMARY KEY (id),
    CONSTRAINT fk_user_dashboards_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_user_dashboards_user_default (user_id, is_default)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE dashboard_widgets (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    dashboard_id BIGINT UNSIGNED NOT NULL,
    widget_type VARCHAR(80) NOT NULL,
    module_key VARCHAR(64) NOT NULL,
    title_override VARCHAR(100) NULL,
    pos_x INT NOT NULL DEFAULT 0,
    pos_y INT NOT NULL DEFAULT 0,
    width INT NOT NULL DEFAULT 1,
    height INT NOT NULL DEFAULT 1,
    config_json JSON NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_dashboard_widgets PRIMARY KEY (id),
    CONSTRAINT fk_dashboard_widgets_dashboard FOREIGN KEY (dashboard_id) REFERENCES user_dashboards (id) ON DELETE CASCADE,
    CONSTRAINT fk_dashboard_widgets_module FOREIGN KEY (module_key) REFERENCES modules (module_key),
    INDEX idx_dashboard_widgets_dashboard (dashboard_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================================
-- 3. SEED INIZIALE DI RUOLI, PERMESSI E MODULI
-- ============================================================================

INSERT INTO roles (code, name, description, system_role) VALUES
    ('ADMIN', 'Amministratore', 'Gestisce utenti, moduli, impostazioni, integrazioni e diagnostica', TRUE),
    ('MEMBER', 'Membro', 'Utilizza i moduli attivi, gestisce contenuti condivisi e propri e la propria dashboard', TRUE),
    ('GUEST', 'Ospite / Limitato', 'Accesso limitato o in sola lettura alle aree autorizzate', TRUE);

INSERT INTO permissions (code, module_key, description) VALUES
    ('USER_MANAGE', 'core', 'Gestione utenti e assegnazione ruoli'),
    ('MODULE_MANAGE', 'core', 'Attivazione, disattivazione e configurazione dei moduli'),
    ('SETTINGS_MANAGE', 'core', 'Modifica delle impostazioni globali dell''installazione'),
    ('DASHBOARD_EDIT', 'core', 'Personalizzazione della propria dashboard e dei widget'),
    ('BOARD_READ', 'family_board', 'Visualizzazione bacheca e attività autorizzate'),
    ('BOARD_WRITE', 'family_board', 'Creazione e modifica di note e attività'),
    ('SHOPPING_READ', 'shopping_list', 'Visualizzazione liste della spesa'),
    ('SHOPPING_WRITE', 'shopping_list', 'Gestione elementi e acquisti nelle liste della spesa'),
    ('HOUSEHOLD_READ', 'household', 'Visualizzazione veicoli e manutenzioni domestiche'),
    ('HOUSEHOLD_WRITE', 'household', 'Gestione veicoli, scadenze e manutenzioni'),
    ('HOMELAB_READ', 'homelab', 'Consultazione stato servizi, infrastruttura e Proxmox in lettura'),
    ('INTEGRATIONS_MANAGE', 'core', 'Configurazione delle integrazioni esterne');

-- ADMIN riceve tutti i permessi
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.code = 'ADMIN';

-- MEMBER riceve i permessi operativi standard (esclusa amministrazione globale)
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'DASHBOARD_EDIT',
    'BOARD_READ',
    'BOARD_WRITE',
    'SHOPPING_READ',
    'SHOPPING_WRITE',
    'HOUSEHOLD_READ',
    'HOMELAB_READ'
)
WHERE r.code = 'MEMBER';

-- GUEST riceve solo lettura di base e modifica dashboard personale
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'DASHBOARD_EDIT',
    'BOARD_READ',
    'SHOPPING_READ'
)
WHERE r.code = 'GUEST';

INSERT INTO modules (module_key, name, module_type, enabled, core_module) VALUES
    ('core', 'Core', 'CORE', TRUE, TRUE),
    ('family_board', 'Family Board & To-do', 'NATIVE', TRUE, FALSE),
    ('shopping_list', 'Shopping List', 'NATIVE', TRUE, FALSE),
    ('household', 'Household (Vehicles & Maintenance)', 'NATIVE', TRUE, FALSE),
    ('homelab', 'HomeLab Management', 'NATIVE', TRUE, FALSE),
    ('home_assistant', 'Home Assistant', 'INTEGRATION', FALSE, FALSE),
    ('proxmox', 'Proxmox VE', 'INTEGRATION', FALSE, FALSE),
    ('nextcloud', 'Nextcloud', 'INTEGRATION', FALSE, FALSE),
    ('jellyfin', 'Jellyfin', 'INTEGRATION', FALSE, FALSE),
    ('navidrome', 'Navidrome', 'INTEGRATION', FALSE, FALSE),
    ('immich', 'Immich', 'INTEGRATION', FALSE, FALSE),
    ('motioneye', 'MotionEye', 'INTEGRATION', FALSE, FALSE);

INSERT INTO app_settings (setting_key, setting_value) VALUES
    ('hub.name', 'HomeHub'),
    ('hub.default_timezone', 'Europe/Rome'),
    ('hub.default_locale', 'it-IT');