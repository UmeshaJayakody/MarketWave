#!/bin/bash
# Database-per-service: each service owns its schema and can only log in to its own database,
# so no service can join another's tables. Cross-service data flows through APIs and events.
set -euo pipefail

create_service_database() {
  local service=$1 password=$2 extensions=$3

  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<-SQL
	CREATE ROLE ${service}_user LOGIN PASSWORD '${password}';
	CREATE DATABASE ${service}_db OWNER ${service}_user;
	REVOKE ALL ON DATABASE ${service}_db FROM PUBLIC;
SQL

  # Extensions need superuser rights, so they are created here rather than by Flyway.
  for extension in $extensions; do
    psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "${service}_db" \
      -c "CREATE EXTENSION IF NOT EXISTS \"${extension}\";"
  done
  echo "created ${service}_db (extensions: ${extensions:-none})"
}

create_service_database identity     "${IDENTITY_DB_PASSWORD:-identity_secret}"         "citext"
create_service_database listing      "${LISTING_DB_PASSWORD:-listing_secret}"           "pg_trgm"
create_service_database search       "${SEARCH_DB_PASSWORD:-search_secret}"             "postgis vector pg_trgm unaccent"
create_service_database site         "${SITE_DB_PASSWORD:-site_secret}"                 "citext pg_trgm"
create_service_database chat         "${CHAT_DB_PASSWORD:-chat_secret}"                 ""
create_service_database commerce     "${COMMERCE_DB_PASSWORD:-commerce_secret}"         ""
create_service_database notification "${NOTIFICATION_DB_PASSWORD:-notification_secret}" ""
create_service_database station      "${STATION_DB_PASSWORD:-station_secret}"           "postgis"
create_service_database rental       "${RENTAL_DB_PASSWORD:-rental_secret}"             "postgis"
create_service_database assistant    "${ASSISTANT_DB_PASSWORD:-assistant_secret}"       "vector"
