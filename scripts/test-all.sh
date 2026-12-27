#!/bin/bash
set +e
cd ~/Documents/PROJET_DEMAT_DGSI

echo "========================================"
echo "  VERIFICATION PROJET_DEMAT_DGSI"
echo "  $(date '+%Y-%m-%d %H:%M:%S')"
echo "========================================"
echo ""

echo "[1/4] Backend - mvn clean test"
cd backend
./scripts/test-backend.sh 2>&1 | grep -E "Tests run:.*Failures|BUILD" | tail -3
BACK_OK=$?
cd ..

echo ""
echo "[2/4] Frontend - npm run build"
cd frontend/Demat_frontend
npm run build 2>&1 | grep -E "Application bundle generation|ERROR" | tail -3
FRONT_OK=$?
cd ../..

echo ""
echo "[3/4] Services actifs"
KC=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8081/realms/demat 2>/dev/null)
BE=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/api/actuator/health 2>/dev/null)
FE=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:4200 2>/dev/null)
echo "  Keycloak 8081 : $KC (200=OK)"
echo "  Backend  8080 : $BE (200=OK)"
echo "  Frontend 4200 : $FE (200=OK)"

echo ""
echo "[4/4] E2E parcours complet (si backend UP)"
if [ "$BE" = "200" ]; then
    ./scripts/test-circuit.sh 2>&1 | grep -E "===|Code suivi|Statut:|OK operation|Fin:"
else
    echo "  Backend non demarre -> E2E ignore"
fi

echo ""
echo "========================================"
echo "  FIN - voir ci-dessus pour le detail"
echo "========================================"
