#!/usr/bin/env bash
# Loads variables from .env and runs the app with the Maven wrapper.
# Usage:
#   ./run.sh                 -> ./mvnw spring-boot:run
#   ./run.sh clean package   -> ./mvnw clean package (any mvnw args)
set -euo pipefail

cd "$(dirname "$0")"
ENV_FILE="${ENV_FILE:-.env}"

if [[ ! -f "$ENV_FILE" ]]; then
  echo "Missing $ENV_FILE. Create it with: cp .env.example .env  (then paste your values)" >&2
  exit 1
fi

# Export every variable defined in the file
set -a
# shellcheck disable=SC1090
source "$ENV_FILE"
set +a

missing=()
for var in AUTH0_MGMT_CLIENT_ID AUTH0_MGMT_CLIENT_SECRET; do
  [[ -n "${!var:-}" ]] || missing+=("$var")
done
if (( ${#missing[@]} )); then
  echo "These required variables are empty in $ENV_FILE: ${missing[*]}" >&2
  exit 1
fi

# Empty optional values would override the yaml defaults with "", so drop them
for var in AUTH0_ROLE_ADMIN_ID AUTH0_ROLE_CLIENTE_ID; do
  [[ -n "${!var:-}" ]] || unset "$var"
done

if (( $# == 0 )); then
  set -- spring-boot:run
fi
exec ./mvnw "$@"
