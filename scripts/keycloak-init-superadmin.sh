#!/bin/bash
set -e
cd "$(dirname "$0")/.."
KC_PWD=$(grep '^KC_ADMIN_PASSWORD=' .env | cut -d= -f2-)

docker compose exec keycloak /opt/keycloak/bin/kcadm.sh config credentials \
  --server http://localhost:8080 --realm master \
  --user admin --password "$KC_PWD"

docker compose exec keycloak /opt/keycloak/bin/kcadm.sh create users -r demat \
  -s username=superadmin -s email=superadmin@demat.bf \
  -s firstName=Idrissa -s lastName=Ouedraogo -s enabled=true 2>/dev/null || true

docker compose exec keycloak /opt/keycloak/bin/kcadm.sh set-password -r demat \
  --username superadmin --new-password 'Test1234!' --temporary=false

docker compose exec keycloak /opt/keycloak/bin/kcadm.sh add-roles -r demat \
  --uusername superadmin --rolename ROLE_SUPER_ADMIN 2>/dev/null || true

docker compose exec keycloak /opt/keycloak/bin/kcadm.sh add-roles -r demat \
  --uusername superadmin --rolename ROLE_ADMIN 2>/dev/null || true

echo "superadmin prêt"
