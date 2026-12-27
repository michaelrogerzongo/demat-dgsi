#!/bin/bash
set -e
cd "$(dirname "$0")/.."

if [ ! -f .env ]; then
    echo "ATTENTION : .env absent."
    echo "  cp .env.example .env"
    echo "  puis renseignez DB_PASSWORD et KC_ADMIN_PASSWORD"
    exit 1
fi

echo "=== Build + up (peut prendre 2-4 min au 1er lancement) ==="
docker compose up -d --build

echo ""
echo "=== Attente que backend et keycloak soient prets ==="
for i in $(seq 1 60); do
    BE=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/api/actuator/health 2>/dev/null || echo 000)
    KC=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8081/realms/demat 2>/dev/null || echo 000)
    if [ "$BE" = "200" ] && [ "$KC" = "200" ]; then
        echo "Backend et Keycloak prets apres ${i} tentatives."
        break
    fi
    sleep 2
done

echo ""
echo "=== URLs ==="
echo "  Frontend  http://localhost:4200"
echo "  Backend   http://localhost:8080/api/actuator/health"
echo "  Keycloak  http://localhost:8081/realms/demat"
echo "  MailHog   http://localhost:8025"
echo ""
echo "Comptes de test (realm demat) : citoyen / agent / admin"
echo "Mot de passe : Test1234!"
