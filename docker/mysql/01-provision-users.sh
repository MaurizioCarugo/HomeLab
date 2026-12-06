#!/bin/bash
set -euo pipefail

: "${MYSQL_DATABASE:?MYSQL_DATABASE is required}"
: "${MYSQL_ROOT_PASSWORD:?MYSQL_ROOT_PASSWORD is required}"
: "${MYSQL_USER:?MYSQL_USER is required}"
: "${MYSQL_PASSWORD:?MYSQL_PASSWORD is required}"
: "${HOMEHUB_MIGRATION_USER:?HOMEHUB_MIGRATION_USER is required}"
: "${HOMEHUB_MIGRATION_PASSWORD:?HOMEHUB_MIGRATION_PASSWORD is required}"

validate_identifier() {
    case "$1" in
        ""|*[!a-zA-Z0-9_]*)
            printf '%s\n' "Database and account names may contain only letters, digits, and underscores." >&2
            exit 1
            ;;
    esac
}

escape_sql_string() {
    local value="${1//\\/\\\\}"
    printf '%s' "${value//\'/\'\'}"
}

validate_identifier "$MYSQL_DATABASE"
validate_identifier "$MYSQL_USER"
validate_identifier "$HOMEHUB_MIGRATION_USER"

if [ "$MYSQL_USER" = "$HOMEHUB_MIGRATION_USER" ]; then
    printf '%s\n' "Runtime and migration MySQL accounts must be different." >&2
    exit 1
fi

escaped_migration_password=$(escape_sql_string "$HOMEHUB_MIGRATION_PASSWORD")

mysql --protocol=socket -uroot -p"$MYSQL_ROOT_PASSWORD" <<SQL
REVOKE ALL PRIVILEGES, GRANT OPTION FROM '${MYSQL_USER}'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON \`${MYSQL_DATABASE}\`.* TO '${MYSQL_USER}'@'%';
CREATE USER IF NOT EXISTS '${HOMEHUB_MIGRATION_USER}'@'%' IDENTIFIED BY '${escaped_migration_password}';
ALTER USER '${HOMEHUB_MIGRATION_USER}'@'%' IDENTIFIED BY '${escaped_migration_password}';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES ON \`${MYSQL_DATABASE}\`.* TO '${HOMEHUB_MIGRATION_USER}'@'%';
SQL
