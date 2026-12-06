CREATE TABLE family_task_series (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    recurrence_frequency VARCHAR(16) NULL,
    monthly_anchor_day INT UNSIGNED NULL,
    active BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_family_task_series PRIMARY KEY (id),
    CONSTRAINT chk_family_task_series_frequency
        CHECK (recurrence_frequency IS NULL OR recurrence_frequency IN ('DAILY', 'WEEKLY', 'MONTHLY')),
    CONSTRAINT chk_family_task_series_monthly_day
        CHECK (monthly_anchor_day IS NULL OR monthly_anchor_day BETWEEN 1 AND 31),
    CONSTRAINT chk_family_task_series_recurrence_state
        CHECK (
            (recurrence_frequency IS NULL AND active = FALSE AND monthly_anchor_day IS NULL)
            OR (recurrence_frequency = 'MONTHLY' AND active = TRUE AND monthly_anchor_day IS NOT NULL)
            OR (recurrence_frequency IN ('DAILY', 'WEEKLY') AND active = TRUE AND monthly_anchor_day IS NULL)
        )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE family_task_occurrences (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    series_id BIGINT UNSIGNED NOT NULL,
    sequence_number INT UNSIGNED NOT NULL,
    title VARCHAR(160) NOT NULL,
    description TEXT NULL,
    due_date DATE NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN',
    assigned_user_id BIGINT UNSIGNED NULL,
    completed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_family_task_occurrences PRIMARY KEY (id),
    CONSTRAINT uq_family_task_occurrences_sequence UNIQUE (series_id, sequence_number),
    CONSTRAINT fk_family_task_occurrences_series
        FOREIGN KEY (series_id) REFERENCES family_task_series (id) ON DELETE RESTRICT,
    CONSTRAINT fk_family_task_occurrences_assignee
        FOREIGN KEY (assigned_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_family_task_occurrences_status CHECK (status IN ('OPEN', 'COMPLETED')),
    INDEX idx_family_task_occurrences_status_due (status, due_date),
    INDEX idx_family_task_occurrences_assignee (assigned_user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
