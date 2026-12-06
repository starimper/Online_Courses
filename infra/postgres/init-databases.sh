#!/usr/bin/env bash
set -euo pipefail

psql --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  --set=identity_password="$IDENTITY_DB_PASSWORD" \
  --set=enrollment_password="$ENROLLMENT_DB_PASSWORD" \
  --set=catalog_password="$CATALOG_DB_PASSWORD" \
  --set=payment_password="$PAYMENT_DB_PASSWORD" <<'SQL'
CREATE ROLE identity_app LOGIN PASSWORD :'identity_password';
CREATE DATABASE identity_db OWNER identity_app;
CREATE ROLE enrollment_app LOGIN PASSWORD :'enrollment_password';
CREATE DATABASE enrollment_db OWNER enrollment_app;
CREATE ROLE catalog_app LOGIN PASSWORD :'catalog_password';
CREATE DATABASE catalog_db OWNER catalog_app;
CREATE ROLE payment_app LOGIN PASSWORD :'payment_password';
CREATE DATABASE payment_db OWNER payment_app;
SQL
