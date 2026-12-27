#!/bin/bash
set -e
cd "$(dirname "$0")/.."

if [ -f .env ]; then
  set -a
  source .env
  set +a
  echo "Variables .env chargees (DB_PASSWORD=${#DB_PASSWORD} chars)"
fi

cd backend
mvn clean test "$@"
