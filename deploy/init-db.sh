#!/bin/sh
set -eu

# O usuário da API administra somente seu banco; não é superusuário do PostgreSQL.
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
    -v app_user="$ELITE_DB_USER" -v app_password="$ELITE_DB_PASSWORD" \
    -v app_database="$ELITE_DB_NAME" <<'SQL'
CREATE USER :"app_user" WITH PASSWORD :'app_password' NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE DATABASE :"app_database" OWNER :"app_user";
SQL
