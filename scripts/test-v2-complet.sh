#!/bin/bash
set -e
export PGPASSWORD=$(grep "^DB_PASSWORD=" ~/Documents/PROJET_DEMAT_DGSI/.env | cut -d= -f2- | tr -d ""
" | xargs)
API=http://localhost:8080/api
KC=http://localhost:8081/realms/demat/protocol/openid-connect/token
PSQL="psql -h localhost -U demat -d demat -tA"

echo "=== 1. Tokens ==="
ADMIN=$(curl -s -X POST $KC -d client_id=demat-frontend -d grant_type=password -d username=admin --data-urlencode password=Test1234! | python3 -c 'import sys,json;print(json.load(sys.stdin)["access_token"])')
CITOYEN=$(curl -s -X POST $KC -d client_id=demat-frontend -d grant_type=password -d username=citoyen --data-urlencode password=Test1234! | python3 -c 'import sys,json;print(json.load(sys.stdin)["access_token"])')
AGENT=$(curl -s -X POST $KC -d client_id=demat-frontend -d grant_type=password -d username=agent --data-urlencode password=Test1234! | python3 -c 'import sys,json;print(json.load(sys.stdin)["access_token"])')
CITSUB=$(python3 -c "import json,base64;t='$CITOYEN'.split('.')[1];t+='='*(-len(t)%4);print(json.loads(base64.urlsafe_b64decode(t))['sub'])")
echo "Citoyen sub: $CITSUB"

echo ""
echo "=== 2. Verif alignement v2 ==="
curl -s -H "Authorization: Bearer $ADMIN" "$API/admin/procedures/CASIER_JUD/versions/2/contenu" -o /tmp/v2-contenu.json
python3 <<'PY'
import json, sys
d = json.load(open('/tmp/v2-contenu.json'))
ops = d["operations"]
codes = [op["code"] for op in ops]
expected = ["DEPOT", "VERIFICATION_PIECES", "INSTRUCTION", "VALIDATION", "DELIVRANCE", "CLOTURE"]
errors = []
if codes != expected: errors.append(f"ordre attendu {expected}, trouve {codes}")
for op in ops:
    for c in op.get("champs", []):
        if c["code"].startswith("CHAMP_"): errors.append(f"champ fantome {c['code']} dans {op['code']}")
total = sum(len(op.get("champs", [])) for op in ops)
if total != 38: errors.append(f"38 champs attendus, {total} trouves")
if errors:
    print("ECHEC v2 non alignee:")
    for e in errors: print("  -", e)
    sys.exit(1)
print("OK v2 alignee (6 ops, 38 champs, ordre CDC)")
PY

echo ""
echo "=== 3. Publication v2 (idempotent) ==="
V2_STATUT=$(curl -s -H "Authorization: Bearer $ADMIN" "$API/admin/procedures/CASIER_JUD/versions/2" | python3 -c 'import sys,json;print(json.load(sys.stdin)["statut"])')
if [ "$V2_STATUT" = "EN_VIGUEUR" ]; then
    echo "v2 deja EN_VIGUEUR, publication skip"
else
    HTTP=$(curl -s -o /tmp/publication.json -w "%{http_code}" -X POST -H "Authorization: Bearer $ADMIN" -H "Content-Type: application/json" -d '{}' "$API/admin/procedures/CASIER_JUD/versions/2/publier")
    echo "HTTP $HTTP"
    if [ "$HTTP" != "200" ]; then echo "ECHEC publication:"; cat /tmp/publication.json; exit 1; fi
fi

echo ""
echo "=== 4. Verif statuts ==="
V1_STATUT=$(curl -s -H "Authorization: Bearer $ADMIN" "$API/admin/procedures/CASIER_JUD/versions/1" | python3 -c 'import sys,json;print(json.load(sys.stdin)["statut"])')
V2_STATUT=$(curl -s -H "Authorization: Bearer $ADMIN" "$API/admin/procedures/CASIER_JUD/versions/2" | python3 -c 'import sys,json;print(json.load(sys.stdin)["statut"])')
echo "v1: $V1_STATUT | v2: $V2_STATUT"
[ "$V1_STATUT" = "REMPLACEE" ] || { echo "ECHEC: v1 attend REMPLACEE"; exit 1; }
[ "$V2_STATUT" = "EN_VIGUEUR" ] || { echo "ECHEC: v2 attend EN_VIGUEUR"; exit 1; }

echo ""
echo "=== 5. Recuperation IDs ==="
V2_ID=$(curl -s -H "Authorization: Bearer $ADMIN" "$API/admin/procedures/CASIER_JUD/versions/2" | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])')
OP_DEPOT_ID=$(python3 -c "import json; d=json.load(open('/tmp/v2-contenu.json')); print([o['id'] for o in d['operations'] if o['code']=='DEPOT'][0])")
CHAMP_PIECE=$(python3 -c "import json; d=json.load(open('/tmp/v2-contenu.json')); op=[o for o in d['operations'] if o['code']=='DEPOT'][0]; print([c['id'] for c in op['champs'] if c['code']=='PIECE_IDENTITE'][0])")
echo "v2: $V2_ID | op DEPOT: $OP_DEPOT_ID | champ PIECE_IDENTITE: $CHAMP_PIECE"

echo ""
echo "=== 6. Creer dossier ==="
BODY="{\"procedureVersionId\":\"$V2_ID\",\"usagerId\":\"$CITSUB\",\"usagerNom\":\"Fatimata Ilboudo\",\"usagerEmail\":\"fatimata@test.bf\"}"
curl -s -X POST -H "Authorization: Bearer $CITOYEN" -H "Content-Type: application/json" -d "$BODY" "$API/dossiers" -o /tmp/dossier.json
DID=$(python3 -c 'import json;print(json.load(open("/tmp/dossier.json"))["id"])')
DREF=$(python3 -c 'import json;print(json.load(open("/tmp/dossier.json"))["reference"])')
echo "Dossier: $DREF ($DID)"

echo ""
echo "=== 7. Tests V17 (3 invalides -> 400 attendus) ==="
test_val() {
    local code="$1" valeur="$2" label="$3"
    local body="{\"dossierId\":\"$DID\",\"operationId\":\"$OP_DEPOT_ID\",\"valeurs\":{\"$code\":\"$valeur\"},\"verifierObligatoires\":false}"
    local http=$(curl -s -o /tmp/val.json -w "%{http_code}" -X POST -H "Authorization: Bearer $CITOYEN" -H "Content-Type: application/json" -d "$body" "$API/champ-valeurs/operation")
    echo "$label -> HTTP $http"
    [ "$http" = "400" ] || { echo "  WARN: attendu 400"; cat /tmp/val.json; }
}
test_val "NOM" "123" "NOM='123' (regex)"
test_val "EMAIL" "pas-un-email" "EMAIL='pas-un-email'"
test_val "NUM_PIECE_IDENTITE" "abc" "NUM_PIECE_IDENTITE='abc'"

echo ""
echo "=== 8. Upload PIECE_IDENTITE ==="
printf "%%PDF-1.4 fake\n" > /tmp/fake-pdf.pdf
HTTP=$(curl -s -o /tmp/upload.json -w "%{http_code}" -X POST -H "Authorization: Bearer $CITOYEN" \
  -F "dossierId=$DID" -F "champId=$CHAMP_PIECE" -F "file=@/tmp/fake-pdf.pdf;type=application/pdf" \
  "$API/champ-valeurs/fichier")
echo "Upload HTTP $HTTP"
[ "$HTTP" = "200" ] || [ "$HTTP" = "201" ] || { echo "ECHEC upload"; cat /tmp/upload.json; exit 1; }

echo ""
echo "=== 9. Sauvegarder valeurs valides ==="
cat > /tmp/valeurs.json <<JSON
{"dossierId":"$DID","operationId":"$OP_DEPOT_ID","verifierObligatoires":true,"valeurs":{
  "TYPE_DEMANDEUR":"PHYSIQUE",
  "CIVILITE":"MME",
  "NOM":"Ilboudo",
  "PRENOMS":"Fatimata",
  "DATE_NAISSANCE":"1994-05-12",
  "LIEU_NAISSANCE":"Bobo-Dioulasso",
  "NATIONALITE":"BURKINABE",
  "NUM_PIECE_IDENTITE":"B1234567",
  "TYPE_BULLETIN":"B3",
  "EMAIL":"fatimata@test.bf",
  "TELEPHONE":"+22670123456",
  "ADRESSE_POSTALE":"01 BP 1234 Ouagadougou"
}}
JSON
HTTP=$(curl -s -o /tmp/valeurs-resp.json -w "%{http_code}" -X POST -H "Authorization: Bearer $CITOYEN" -H "Content-Type: application/json" -d @/tmp/valeurs.json "$API/champ-valeurs/operation")
echo "Sauvegarde valeurs HTTP $HTTP"
[ "$HTTP" = "200" ] || [ "$HTTP" = "201" ] || { echo "ECHEC valeurs"; cat /tmp/valeurs-resp.json; exit 1; }

echo ""
echo "=== 10. Deposer (SOUMIS) ==="
BODY="{\"dossierId\":\"$DID\",\"nouveauStatut\":\"SOUMIS\",\"commentaire\":null}"
HTTP=$(curl -s -o /tmp/soumis.json -w "%{http_code}" -X POST -H "Authorization: Bearer $CITOYEN" -H "Content-Type: application/json" -d "$BODY" "$API/dossiers/transition")
echo "SOUMIS HTTP $HTTP"
[ "$HTTP" = "200" ] || { echo "ECHEC SOUMIS"; cat /tmp/soumis.json; exit 1; }
ST=$($PSQL -c "SELECT statut FROM dossiers WHERE id='$DID'")
CS=$($PSQL -c "SELECT code_suivi FROM dossiers WHERE id='$DID'")
echo "Statut: $ST | Code suivi: $CS"

echo ""
echo "=== 11. Circuit agent ==="
REV=$($PSQL -c "SELECT revision FROM dossiers WHERE id='$DID'")
HTTP=$(curl -s -o /tmp/prise.json -w "%{http_code}" -X POST -H "Authorization: Bearer $AGENT" -H "Content-Type: application/json" -d "{\"revision\":$REV}" "$API/dossiers/$DREF/prendre-en-charge")
echo "Prise en charge HTTP $HTTP"

REV=$($PSQL -c "SELECT revision FROM dossiers WHERE id='$DID'")
HTTP=$(curl -s -o /tmp/decide.json -w "%{http_code}" -X POST -H "Authorization: Bearer $AGENT" -H "Content-Type: application/json" -d "{\"revision\":$REV,\"decision\":\"VALIDE\"}" "$API/dossiers/$DREF/decider")
echo "VALIDE HTTP $HTTP"
ST=$($PSQL -c "SELECT statut FROM dossiers WHERE id='$DID'")
OP=$($PSQL -c "SELECT op.code FROM dossiers d JOIN operations op ON op.id=d.operation_courante_id WHERE d.id='$DID'")
echo "Statut: $ST | Op courante: $OP"

echo ""
echo "=== 12. Historique ==="
psql -h localhost -U demat -d demat -c "SELECT op.code, ho.numero_ordre, ho.decision, ho.courante, ho.pris_en_charge_par_nom FROM historique_operations ho JOIN operations op ON op.id=ho.operation_id JOIN dossiers d ON d.id=ho.dossier_id WHERE d.reference='$DREF' ORDER BY ho.arrivee;"

echo ""
echo "=== 13. Notifications ==="
psql -h localhost -U demat -d demat -c "SELECT type_notification, sujet, statut FROM notifications WHERE metadonnees_json->>'reference' = '$DREF' ORDER BY date_creation;"

echo ""
echo "=== FIN — dossier $DREF ==="
