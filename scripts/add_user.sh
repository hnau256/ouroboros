#!/usr/bin/env bash
set -euo pipefail

root_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
db_file="${1:-$root_dir/app/db.sqlite}"

fail() {
    echo "$1" >&2
    exit 1
}

sql_quote() {
    local quote="'"
    printf "'%s'" "${1//$quote/$quote$quote}"
}

command -v sqlite3 > /dev/null || fail "sqlite3 is not installed"
command -v htpasswd > /dev/null || fail "htpasswd is not installed"

[[ -f "$db_file" ]] || fail "Database $db_file does not exist, start the server once to create it"

credentials_table="$(sqlite3 "$db_file" "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'password_credentials'")"
[[ -n "$credentials_table" ]] || fail "Database $db_file is not migrated, start the server once to migrate it"

read -r -p "Login: " login
[[ -n "$login" ]] || fail "Login is empty"

existing_login="$(sqlite3 "$db_file" "SELECT login FROM password_credentials WHERE login = $(sql_quote "$login")")"
[[ -z "$existing_login" ]] || fail "User '$login' already exists"

read -r -s -p "Password: " password
echo
[[ -n "$password" ]] || fail "Password is empty"

read -r -s -p "Repeat password: " password_repeat
echo
[[ "$password" == "$password_repeat" ]] || fail "Passwords do not match"

password_hash="$(printf '%s' "$password" | htpasswd -niBC 12 user | cut -d: -f2)"
user_id="$(uuidgen | tr '[:upper:]' '[:lower:]')"

sqlite3 -bail "$db_file" <<SQL
PRAGMA foreign_keys = ON;
.timeout 5000
BEGIN;
INSERT INTO users (user_id) VALUES ($(sql_quote "$user_id"));
INSERT INTO password_credentials (login, user_id, password_hash)
VALUES ($(sql_quote "$login"), $(sql_quote "$user_id"), $(sql_quote "$password_hash"));
COMMIT;
SQL

echo "User '$login' added to $db_file"
