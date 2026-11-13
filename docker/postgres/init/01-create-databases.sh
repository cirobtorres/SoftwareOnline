#!/bin/bash
set -e

for var in STORE_USER STORE_DB STORE_PASSWORD \
           PAYMENT_USER PAYMENT_DB PAYMENT_PASSWORD; do
  if [ -z "${!var}" ]; then
    echo "ERROR: variable $var is empty." >&2
    exit 1
  fi
done

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
  -v store_user="$STORE_USER" \
  -v store_db="$STORE_DB" \
  -v store_pass="$STORE_PASSWORD" \
  -v payment_user="$PAYMENT_USER" \
  -v payment_db="$PAYMENT_DB" \
  -v payment_pass="$PAYMENT_PASSWORD" <<'EOSQL'

CREATE USER :"store_user" WITH PASSWORD :'store_pass';
CREATE DATABASE :"store_db" OWNER :"store_user";

CREATE USER :"payment_user" WITH PASSWORD :'payment_pass';
CREATE DATABASE :"payment_db" OWNER :"payment_user";
EOSQL