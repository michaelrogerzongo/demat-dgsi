#!/bin/bash
set -e

# Charge .env et exporte PGPASSWORD (base Docker ou locale)
if [ -f .env ]; then
    export PGPASSWORD=$(grep -E '^DB_PASSWORD=' .env | cut -d= -f2-)
fi

API=http://localhost:8080/api
KC=http://localhost:8081/realms/demat/protocol/openid-connect/token
PSQL="psql -h localhost -U demat -d demat -tA"

# api <token> <method> <path> <body_file> <out_file>
api() {
    local TOK="$1" M="$2" P="$3" BF="$4" OF="$5"
    local CODE
    if [ -n "$BF" ]; then
        CODE=$(curl -s -w "%{http_code}" -o "$OF" -X "$M" -H "Authorization: Bearer $TOK" -H "Content-Type: application/json" -d @"$BF" "$API$P")
    else
        CODE=$(curl -s -w "%{http_code}" -o "$OF" -X "$M" -H "Authorization: Bearer $TOK" "$API$P")
    fi
    if [[ ! "$CODE" =~ ^2 ]]; then
        echo "ERREUR HTTP $CODE sur $M $P"
        cat "$OF"
        echo ""
        exit 1
    fi
}

echo "=== 1. Tokens ==="
curl -s -X POST $KC -d client_id=demat-frontend -d grant_type=password -d username=citoyen --data-urlencode password=Test1234! -o /tmp/cit.json
curl -s -X POST $KC -d client_id=demat-frontend -d grant_type=password -d username=agent --data-urlencode password=Test1234! -o /tmp/agent.json
python3 -c 'import json;open("/tmp/cit","w").write(json.load(open("/tmp/cit.json"))["access_token"])'
python3 -c 'import json;open("/tmp/agent","w").write(json.load(open("/tmp/agent.json"))["access_token"])'
CITSUB=$(python3 -c 'import json,base64;t=open("/tmp/cit").read().split(".")[1];t+="="*(-len(t)%4);print(json.loads(base64.urlsafe_b64decode(t))["sub"])')
echo "Citoyen sub: $CITSUB"

echo ""
echo "=== 2. Version EN_VIGUEUR ==="
VID=$($PSQL -c "SELECT pv.id FROM procedure_versions pv JOIN procedures p ON p.id = pv.procedure_id WHERE p.code = 'CASIER_JUD' AND pv.statut = 'EN_VIGUEUR' LIMIT 1")
echo "Version: $VID"

echo ""
echo "=== 3. Creer dossier ==="
printf '{"procedureVersionId":"%s","usagerId":"%s","usagerNom":"Fatimata","usagerEmail":"f@t.bf"}' "$VID" "$CITSUB" > /tmp/body.json
api "$(cat /tmp/cit)" POST /dossiers /tmp/body.json /tmp/d.json
DID=$(python3 -c 'import json;print(json.load(open("/tmp/d.json"))["id"])')
DREF=$(python3 -c 'import json;print(json.load(open("/tmp/d.json"))["reference"])')
echo "Dossier: $DREF ($DID)"

echo ""
echo "=== 4. SOUMIS ==="
printf '{"dossierId":"%s","nouveauStatut":"SOUMIS","commentaire":null}' "$DID" > /tmp/body.json
api "$(cat /tmp/cit)" POST /dossiers/transition /tmp/body.json /tmp/d.json
REV=$($PSQL -c "SELECT revision FROM dossiers WHERE id='$DID'")
OP=$($PSQL -c "SELECT operation_courante_id FROM dossiers WHERE id='$DID'")
CS=$($PSQL -c "SELECT code_suivi FROM dossiers WHERE id='$DID'")
echo "Rev: $REV | Op: $OP | Code suivi: $CS"

echo ""
echo "=== 5. Prise en charge ==="
printf '{"revision":%s}' "$REV" > /tmp/body.json
api "$(cat /tmp/agent)" POST /dossiers/$DREF/prendre-en-charge /tmp/body.json /tmp/d.json
REV=$($PSQL -c "SELECT revision FROM dossiers WHERE id='$DID'")
ST=$($PSQL -c "SELECT statut FROM dossiers WHERE id='$DID'")
echo "Rev: $REV | Statut: $ST"

echo ""
echo "=== 6. COMPLEMENT_DEMANDE ==="
printf '{"revision":%s,"decision":"COMPLEMENT_DEMANDE","commentaire":"Scan complet SVP"}' "$REV" > /tmp/body.json
api "$(cat /tmp/agent)" POST /dossiers/$DREF/decider /tmp/body.json /tmp/d.json
REV=$($PSQL -c "SELECT revision FROM dossiers WHERE id='$DID'")
ST=$($PSQL -c "SELECT statut FROM dossiers WHERE id='$DID'")
echo "Rev: $REV | Statut: $ST"

echo ""
echo "=== 7. Reponse citoyen (public, sans auth) ==="
printf '{"codeSuivi":"%s","commentaire":"Voici le scan"}' "$CS" > /tmp/body.json
CODE=$(curl -s -w "%{http_code}" -o /tmp/d.json -X POST -H "Content-Type: application/json" -d @/tmp/body.json "$API/public/dossiers/$DREF/repondre-complement")
if [[ ! "$CODE" =~ ^2 ]]; then echo "ERREUR HTTP $CODE etape 7"; cat /tmp/d.json; echo ""; exit 1; fi
REV=$($PSQL -c "SELECT revision FROM dossiers WHERE id='$DID'")
ST=$($PSQL -c "SELECT statut FROM dossiers WHERE id='$DID'")
echo "Rev: $REV | Statut: $ST"

echo ""
echo "=== 8. VALIDE (agent pre-assigne) ==="
printf '{"revision":%s,"decision":"VALIDE"}' "$REV" > /tmp/body.json
api "$(cat /tmp/agent)" POST /dossiers/$DREF/decider /tmp/body.json /tmp/d.json
OP2=$($PSQL -c "SELECT operation_courante_id FROM dossiers WHERE id='$DID'")
ST=$($PSQL -c "SELECT statut FROM dossiers WHERE id='$DID'")
echo "Op: $OP2 | Statut: $ST"
if [ "$OP2" != "$OP" ]; then echo "OK operation suivante"; else echo "KO meme operation"; exit 1; fi

echo ""
echo "=== 9. Historique ==="
psql -h localhost -U demat -d demat -c "SELECT op.code, ho.numero_ordre, ho.decision, ho.courante, ho.pris_en_charge_par_nom FROM historique_operations ho JOIN operations op ON op.id = ho.operation_id JOIN dossiers d ON d.id = ho.dossier_id WHERE d.reference = '$DREF' ORDER BY ho.arrivee;"

echo ""
echo "=== 10. Observation ==="
printf '{"contenu":"Acte conforme."}' > /tmp/body.json
api "$(cat /tmp/agent)" POST /dossiers/$DREF/observations /tmp/body.json /tmp/d.json
cat /tmp/d.json

echo ""
echo "=== Fin: $DREF ==="
