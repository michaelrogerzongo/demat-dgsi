#!/bin/bash
set -e

# Charge .env et exporte PGPASSWORD (base Docker ou locale)
if [ -f .env ]; then
    export PGPASSWORD=$(grep -E '^DB_PASSWORD=' .env | cut -d= -f2-)
fi
API=http://localhost:8080/api
KC=http://localhost:8081/realms/demat/protocol/openid-connect/token
PSQL="psql -h localhost -U demat -d demat -tA"

curl -s -X POST $KC -d client_id=demat-frontend -d grant_type=password -d username=citoyen --data-urlencode password=Test1234! -o /tmp/cit.json
curl -s -X POST $KC -d client_id=demat-frontend -d grant_type=password -d username=agent --data-urlencode password=Test1234! -o /tmp/agent.json
python3 -c 'import json;open("/tmp/cit","w").write(json.load(open("/tmp/cit.json"))["access_token"])'
python3 -c 'import json;open("/tmp/agent","w").write(json.load(open("/tmp/agent.json"))["access_token"])'
CITSUB=$(python3 -c 'import json,base64;t=open("/tmp/cit").read().split(".")[1];t+="="*(-len(t)%4);print(json.loads(base64.urlsafe_b64decode(t))["sub"])')
VID=$($PSQL -c "SELECT pv.id FROM procedure_versions pv JOIN procedures p ON p.id = pv.procedure_id WHERE p.code = 'CASIER_JUD' AND pv.statut = 'EN_VIGUEUR' LIMIT 1")

printf '{"procedureVersionId":"%s","usagerId":"%s","usagerNom":"Fatimata","usagerEmail":"f@t.bf"}' "$VID" "$CITSUB" > /tmp/body.json
curl -s -X POST -H "Authorization: Bearer $(cat /tmp/cit)" -H "Content-Type: application/json" -d @/tmp/body.json $API/dossiers -o /tmp/d.json
DID=$(python3 -c 'import json;print(json.load(open("/tmp/d.json"))["id"])')
DREF=$(python3 -c 'import json;print(json.load(open("/tmp/d.json"))["reference"])')

printf '{"dossierId":"%s","nouveauStatut":"SOUMIS","commentaire":null}' "$DID" > /tmp/body.json
curl -s -X POST -H "Authorization: Bearer $(cat /tmp/cit)" -H "Content-Type: application/json" -d @/tmp/body.json $API/dossiers/transition -o /tmp/d.json
REV=$($PSQL -c "SELECT revision FROM dossiers WHERE id='$DID'")
CS=$($PSQL -c "SELECT code_suivi FROM dossiers WHERE id='$DID'")

printf '{"revision":%s}' "$REV" > /tmp/body.json
curl -s -X POST -H "Authorization: Bearer $(cat /tmp/agent)" -H "Content-Type: application/json" -d @/tmp/body.json $API/dossiers/$DREF/prendre-en-charge -o /tmp/d.json
REV=$($PSQL -c "SELECT revision FROM dossiers WHERE id='$DID'")

printf '{"revision":%s,"decision":"COMPLEMENT_DEMANDE","commentaire":"Scan complet de lacte de naissance SVP"}' "$REV" > /tmp/body.json
curl -s -X POST -H "Authorization: Bearer $(cat /tmp/agent)" -H "Content-Type: application/json" -d @/tmp/body.json $API/dossiers/$DREF/decider -o /tmp/d.json

echo ""
echo "=========================================="
echo "  Dossier : $DREF"
echo "  Code    : $CS"
echo "  Statut  : $($PSQL -c "SELECT statut FROM dossiers WHERE id='$DID'")"
echo "=========================================="
echo ""
echo "Test navigateur : http://localhost:4200/suivi/$DREF?code=$CS"
echo "Test curl : curl -s '$API/public/dossiers/$DREF?codeSuivi=$CS' | python3 -m json.tool"
