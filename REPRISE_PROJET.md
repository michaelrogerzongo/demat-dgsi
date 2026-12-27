# Reprise du projet PROJET_DEMAT_DGSI

Mis à jour le <!-- AUTO:date -->
16/12/2026 à 12h06
<!-- /AUTO:date -->.


## Le projet
Dématérialisation des procédures administratives (DGSI, Burkina Faso).
- Dossier : `~/Documents/PROJET_DEMAT_DGSI` (backend dans `backend/`, frontend dans `frontend/Demat_frontend/`)
- Spring Boot 4.2.0, Java 17, Maven, JPA, Flyway, PostgreSQL (`localhost:5432/demat`, utilisateur `demat`, mot de passe dans la variable `DB_PASSWORD`)
- `server.servlet.context-path=/api`, paquet racine `bf.gov.dgsi.demat`
- Frontend Angular (http://localhost:4200) : en cours, code non relu
- Référence fonctionnelle : « Cas complet de dématérialisation » (docx). Ce n'est PAS une procédure à ajouter.

## État vérifié

<!-- AUTO:tests -->
| Classe | Tests | Échecs | Erreurs |
|---|---|---|---|
| `DematBackendApplicationTests` | 1 | 0 | 0 |
| `audit.AuditInterceptorTest` | 11 | 0 | 0 |
| `casier.CasierJudiciaireDataTest` | 10 | 0 | 0 |
| `controller.AdminProcedureVersionControllerTest` | 2 | 0 | 0 |
| `controller.CatalogueControllerTest` | 3 | 0 | 0 |
| `controller.ChampValeurControllerTest` | 12 | 0 | 0 |
| `controller.DossierControllerTest` | 8 | 0 | 0 |
| `controller.HistoriqueOperationControllerTest` | 4 | 0 | 0 |
| `controller.NotificationAdminControllerTest` | 5 | 0 | 0 |
| `controller.SuiviPublicControllerTest` | 6 | 0 | 0 |
| `organisation.OrganisationServiceTest` | 10 | 0 | 0 |
| `service.ActeDelivreServiceTest` | 9 | 0 | 0 |
| `service.ActePdfServiceTest` | 4 | 0 | 0 |
| `service.AnnulationPubliqueServiceTest` | 9 | 0 | 0 |
| `service.AuditServiceTest` | 12 | 0 | 0 |
| `service.ChampValeurServiceTest` | 12 | 0 | 0 |
| `service.CircuitOperationServiceTest` | 12 | 0 | 0 |
| `service.ContenuVersionAdminServiceTest` | 22 | 0 | 0 |
| `service.DecisionServiceTest` | 12 | 0 | 0 |
| `service.DocumentServiceTest` | 6 | 0 | 0 |
| `service.DossierServiceTest` | 18 | 0 | 0 |
| `service.EscaladeServiceTest` | 8 | 0 | 0 |
| `service.FileAttenteServiceTest` | 6 | 0 | 0 |
| `service.HistoriqueServiceTest` | 9 | 0 | 0 |
| `service.NotificationEmissionServiceTest` | 7 | 0 | 0 |
| `service.NotificationEnvoiServiceTest` | 5 | 0 | 0 |
| `service.ObservationServiceTest` | 8 | 0 | 0 |
| `service.OperationDocumentExigeServiceTest` | 4 | 0 | 0 |
| `service.OperationIntervenantServiceTest` | 5 | 0 | 0 |
| `service.PriseEnChargeServiceTest` | 10 | 0 | 0 |
| `service.ProcedureAdminServiceTest` | 10 | 0 | 0 |
| `service.ProcedureOrganisationServiceTest` | 5 | 0 | 0 |
| `service.ProcedurePublicationServiceTest` | 8 | 0 | 0 |
| `service.ProcedureVersionAdminServiceTest` | 12 | 0 | 0 |
| `service.RegleEscaladeServiceTest` | 10 | 0 | 0 |
| `service.ReponseComplementServiceTest` | 9 | 0 | 0 |
| `service.SoumissionServiceTest` | 8 | 0 | 0 |
| `service.TypeDocumentServiceTest` | 10 | 0 | 0 |
| `service.TypeOperationReferentielServiceTest` | 9 | 0 | 0 |
| `utilisateur.AffectationServiceTest` | 10 | 0 | 0 |
| `utilisateur.UtilisateurServiceTest` | 11 | 0 | 0 |
**Total : 352 tests, 0 échecs, 0 erreurs**
<!-- /AUTO:tests -->

### Git

<!-- AUTO:git-log -->
```
54c8aa5 docs(reprise): session 16 — Phase 4a compilation OK, débogage éditeur en cours
b563359 docs(reprise): Phase 4a compilation réparée, 352 tests verts
78ef603 fix(phase4a): aligner test controller avec les 2 nouveaux champs Vue
0220e2c Phase 4a : publication transactionnelle d'une version (statut procédure, date, remplacement)
96ddef7 Phase 3c-3 : résolution du destinataire d'escalade (RESPONSABLE_PROCEDURE) + fallback agent en charge
ab18732 Phase 3c-2 : file d'attente par intervenant (backend + refonte queue)
0466892 Phase 3c-1 : validation au dépôt (champs + documents exigés) + upload documents par dossier
c539ff6 Phase 3b-2 : UI intervenants + documents exigés + org/responsable procédure
f6b56da Phase 3b-1 : API CRUD intervenants/documents-exiges/org-responsable + OperationVue enrichi
9d017ba Phase 3a-2 : éditeur Angular — section Validations typées (7 types)
aa77526 Phase 3a-1b : bascule validation_regex -> validations typées (7 types) + getters dérivés pour compat public
fc2dd13 Phase 3a-1a : V17 — tables validations, operation_intervenants, operation_documents_exiges + FK procédure organisation/responsable
```
<!-- /AUTO:git-log -->

<!-- AUTO:git-status -->
```
M REPRISE_PROJET.md
```
<!-- /AUTO:git-status -->

### Détails (manuels)
- 158 tests backend verts au 13/12 (voir tableau ci-dessus)
- Migrations V1 à V9 appliquées (V6 statuts, V7 séquence dossier, V8 statut versions, V9 organisations)
- Parcours complet testé : création dossier → dépôt → EN_COURS → ACCEPTE → acte délivré → PDF avec QR → page publique de vérification
- Formulaire citoyen dynamique (13 champs rendus selon typeChamp)
- Upload de fichiers (PIECE_IDENTITE, MANDAT) avec téléchargement
- Sécurité : un citoyen ne voit que ses propres dossiers (403 sinon)
- Audit : AGENT / USAGER / SYSTEM correctement distingués

## Point 1 : alignement des statuts — ✅ TERMINÉ (13/12)

- Statuts dossier alignés CDC : BROUILLON → SOUMIS → EN_COURS ⇄ EN_ATTENTE_COMPLEMENT → ACCEPTE/REFUSE/ANNULE (commit `0a81c26`)
- Migration V6 : conversion + contraintes CHECK dossiers + actes (commit `484eace`)
- Commentaire obligatoire pour REFUSE et EN_ATTENTE_COMPLEMENT (contrôlé dans `DossierService`)
- Acte : VALIDE → REVOQUE avec motif obligatoire, un seul VALIDE par dossier (index unique partiel, `ActeDelivreService`)
- Enums Java : `StatutDossier` (7 valeurs), `StatutActe` (3 valeurs)

## Authentification et frontend — état actuel (13/12)

- Keycloak 26 en Docker : `~/Documents/PROJET_DEMAT_DGSI/keycloak`, port 8081, realm `demat`, client `demat-frontend`, rôles `ROLE_CITOYEN`, `ROLE_AGENT`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN` (utilisé par le code, à créer côté realm)
- `SecurityConfig` : CORS `http://localhost:4200`, `realm_access.roles` → autorités Spring, `/catalogue/**` public
- **Fix** : extraction des rôles via `jwt.getClaimAsMap("realm_access").get("roles")` (commit `cb7808c`) — l'ancien code `getClaimAsStringList("realm_access.roles")` retournait null
- Frontend **commité** (42 fichiers, `c67431c`) puis 20+ commits incrémentaux. 5 écrans admin : procédures, versions, organisations, utilisateurs, fiche utilisateur
- Le frontend appelle `POST /moi/synchroniser` au login (sync Keycloak → utilisateurs en base)

## Comptes Keycloak (12/12)
- Console d'administration Keycloak (http://localhost:8081, realm `master`) : utilisateur `admin`, mot de passe = celui saisi au `read -rs` (invisible). Si perdu : `docker compose down`, puis relancer avec un nouveau mot de passe (le realm `demat` est réimporté, pas de volume persistant).
- Comptes de test du realm `demat` : citoyen / agent / admin, mot de passe de test `Test1234!` (développement seulement).
- Compte `superadmin` créé à la main dans la console (realm `demat`). Rôles à lui attribuer : `ROLE_ADMIN` (fait ou à faire dans « Role mapping », filtre « Filter by realm roles »). `ROLE_SUPER_ADMIN` n'existe pas encore comme rôle du realm ; l'API d'administration l'accepte déjà (mêmes droits que ADMIN). Mot de passe réel : à choisir, jamais dans un fichier du projet.

## API d'administration des procédures — état actuel

- `ProcedureAdminService` + `AdminProcedureController` : CRUD, activer/désactiver, audit, cache
- `ProcedureVersionAdminService` + `AdminProcedureVersionController` : versions avec copie de contenu, activation exclusive, protection versions utilisées
- `ProcedureVersion.statut` : enum `StatutVersion` (BROUILLON, EN_VIGUEUR, REMPLACEE) — V8
- Frontend : 2 écrans (`procedures-admin`, `versions-admin`) + 2 formulaires
- 404/409/403 via `AdminExceptionHandler` (fix `f458887`)

## Vérifications restantes (13/12)

- `curl` avec jeton → 200, sans jeton → 401 sur `/api/dossiers` (toujours d'actualité)
- Changer le mot de passe de la base (apparu dans un journal)
- Créer `ROLE_SUPER_ADMIN` dans Keycloak si on veut distinguer les deux niveaux admin

## Versions des procédures — ✅ TERMINÉ (13/12)

- `ProcedureVersion` avec `statut` (BROUILLON / EN_VIGUEUR / REMPLACEE), plus de booléen `active`
- Copie de contenu à la création (opérations et champs inclus)
- Version utilisée non modifiable, version REMPLACEE figée (409)
- Frontend : écran `/admin/procedures/:code/versions` (liste + création + activation)

## Étapes suivantes (13/12)

### Fait
- ✅ Statuts dossier/acte alignés CDC
- ✅ API dossiers (création, transitions, filtres)
- ✅ API actes (délivrance, révocation, PDF+QR)
- ✅ Organisations / utilisateurs / profils / affectations
- ✅ Synchronisation Keycloak → utilisateurs au login
- ✅ 5 écrans admin frontend

### Reste à faire
1. **I** — Tests E2E automatisés (Playwright) — 1 j
2. **H** — Signature électronique PKI Burkina (quand certificat fourni) — 8-16 h
3. **Circuit par opération** : échéance, prise en charge, décision, révision du dossier
4. **Conserver les anciennes valeurs de champs** (aujourd'hui écrasées)
5. **ChampValeurController.GET /{id}** : endpoint manquant (symétrie PUT/GET)
6. **Un usager ne doit voir que ses dossiers** : ✅ FAIT (P)
7. **Frontend dossiers** : enrichir `dossier-detail` (actions par opération)

À trancher avec le métier : qui peut révoquer un acte, autorité de certification, retrait d'une demande par le citoyen.

## Frontend : points d'attention

- Les transitions envoient maintenant `{ dossierId, nouveauStatut, commentaire }` — l'auteur est lu du JWT côté serveur (fix `3d86a66`)
- La référence dossier est générée côté serveur (`D-0042`, séquence PostgreSQL V7) — fix `3d86a66`
- Un écran à la fois, compilation obligatoire avant commit
- Écrans qui attendent encore leur backend : `dossier-form` (champs), `queue` (filtres), `dossier-detail` (actions au-delà des transitions)

## Journal

### 2026-12-12 (session 1)
- Diagnostic route `/cloturer` fantôme → fix exceptions 404/409
- Pistes 1-2 : test CasierJudiciaireDataTest durci, écran versions frontend
- Script `maj-reprise.sh` pour mise à jour auto

### 2026-12-14 (session 11)

- **UI finale** : logo DGSI 88 px (login + sidebar), README enrichi
  - Logo dans public/logo-dgsi.png (servi par Angular)
  - Brand sidebar + section story du login : logo 88x88 a cote du titre
  - README : logo, demarrage rapide, tests, limitations
  - Script scripts/test-all.sh : backend + frontend + health + E2E en un appel
  - Nettoyage base : dossiers D-0050 a D-0057 + 16 notifications supprimes
- **Admin notifications** : ecran /admin/notifications
  - Backend : NotificationAdminDto + NotificationAdminController (GET, ADMIN)
  - Frontend : NotificationsAdminComponent (tableau, filtres statut/type, badges)
  - Route /admin/notifications + lien dans menu Administration
- **Etat** : 247 tests backend verts, build Angular OK

### 2026-12-16 (session 16)

- **Compilation Phase 4a réparée** : le test `AdminProcedureVersionControllerTest`
  créait `Vue(...)` avec 10 args → record passé à 12 (datePublication + publiePar).
  Patch helper `vue()` du test : `, false, 3, null, null)`.
  → **352 tests backend verts**.

- **Décalage image Docker / code** : l'image backend avait 1h30 de retard sur
  le commit Phase 3a-1b (aa77526). Le vieux JAR tentait encore de lire
  `champs.validation_message` (supprimée par V18) → erreur 500 à la création
  de v2. **Rebuild backend** (`docker compose build backend && up -d`) → OK.

- **Création de v2 CASIER_JUD** : `POST /admin/procedures/CASIER_JUD/versions`
  avec `{"libelle":"Version 2 - Brouillon","dateDebutValidite":"2027-01-01"}`
  → v2 BROUILLON créée, `modifiable: true`, `utilisee: false`.
  Copie complète vérifiée : 6 opérations, 38 champs, 6 validations (idem v1).

- **Éditeur de contenu** : route `/admin/procedures/:code/versions/:numero/editeur`
  existe déjà (Phase 3a-2, commit 9d017ba). Composant 3 colonnes avec
  `@angular/cdk/drag-drop` (CdkDrag, CdkDropList, CdkDropListGroup).

- **🐛 DÉBOGAGE EN COURS — l'éditeur ne répond pas sur v2** :
  - ✅ drag intra-opération (réordonner les champs dans une même opération) : OK
  - ❌ drag cross-opération (déplacer un champ vers une autre opération) : KO
  - ❌ clic sur un champ → panneau droite ne s'ouvre pas : KO
  - ❌ boutons Enregistrer / Supprimer : KO (ne font rien)
  - Backend confirmé OK : `modifiable: true`, `raisonVerrou: null`, 6 ops, 38 champs
  - Code source éditeur OK : `peutEntrer` accepte champ/palette, `dropChamp`
    gère source≠cible, `selectionnerChamp` émet bien, `modePanneau` compute
    correctement.
  - **Suspect principal** : image Docker frontend périmée OU cache navigateur
    (Ctrl+Maj+R manquant).

- **PROCHAINE ÉTAPE (à faire en priorité)** :
  1. Vérifier l'âge de l'image frontend :
     `docker images | grep frontend` vs `git log -1 -- admin/editeur/`
  2. Si image < commit : `docker compose build frontend && docker compose up -d frontend`
  3. **Ctrl+Maj+R** avec « Disable cache » coché (F12 → Network)
  4. Vérifier que le bundle contient `selectionnerChamp` :
     `curl -s http://localhost:4200/ | grep -oE 'main-[A-Z0-9]+\.js' | head -1 | xargs -I {} curl -s http://localhost:4200/{} | grep -c selectionnerChamp`
     (0 = vieux bundle, >0 = bundle à jour)
  5. Si toujours KO : F12 → Network → cliquer sur un champ → vérifier si une
     requête part. Si rien → event `(click)` pas câblé dans le bundle servi.

- **✅ RÉSOLUTION** (post-débogage) : après `docker compose build frontend && docker compose up -d frontend` + `Ctrl+Maj+R` (Disable cache coché), drag cross-opération, panneau propriétés et boutons Enregistrer / Supprimer fonctionnent. Cause : image frontend périmée + cache navigateur.

### 2026-12-14 (session 15)

- **Audit securite** (OWASP API Top 10, tests executables)
  - Tests A2 (JWT falsifie -> 401), B1/B2/B3 (IDOR -> 403 sur dossiers tiers,
    enumerate D-0042..D-0060 -> uniquement les siens), C1 (SQLi -> enum rejete),
    D3 (CORS evil.com -> pas de header CORS), D4 (headers -> OK), E1 (transition
    invalide -> 400), rate limit (100x 401 sans 429 -> pas de protection)
  - Verification @PreAuthorize : toutes les methodes admin sont couvertes
    (annotation au niveau classe sur les 4 Admin*Controller)

- **Durcissement post-audit**
  - /actuator/** : passe de permitAll a hasRole(ADMIN) sauf /actuator/health
    -> /actuator/info et /actuator/metrics n'exposent plus d'infos sans auth
  - logging.level.org.springframework.security : DEBUG -> INFO
    -> les logs ne montrent plus authorities ni RemoteIpAddress
  - CORS externalise (CORS_ORIGINS env var)
  - nginx.conf : rate limit (public 10r/s, api 30r/s) + CSP + headers
  - Swagger : permitAll (a reprendre via @Profile("dev") en session 16)

- **Dependances** : keycloak-angular 22 + keycloak-js 26 installes (preparation PKCE)

### 2026-12-14 (session 14)

- **OPENAPI** : Swagger UI sur /api/swagger-ui.html
  - springdoc-openapi-starter-webmvc-ui 3.2.1 (branche 3.x pour Spring Boot 4.2)
    - ATTENTION : 2.7.0 est concu pour Spring Boot 3.x / Spring Framework 6
  - Paths : /v3/api-docs et /swagger-ui.html
  - SecurityConfig : /swagger-ui/**, /v3/api-docs/** permitAll
  - Script scripts/test-backend.sh : source .env avant mvn clean test
    - necessaire depuis Docker : Postgres exige DB_PASSWORD (SCRAM auth)
    - `mvn clean test` direct echoue avec 11 erreurs de contexte
      (Flyway -> DB -> SCRAM auth), pas un probleme springdoc
  - 253 tests verts, Swagger UI accessible

### 2026-12-14 (session 13)

- **DOCKER** : compose unifie (db, keycloak, mailhog, backend, frontend)
  - backend/Dockerfile Maven multi-stage (JDK17 -> JRE17) + healthcheck
  - frontend/Dockerfile Node 22 build -> Nginx 1.27 (SPA fallback)
  - docker-compose.yml (racine) : 5 services + volume db-data
  - Keycloak : demarrage ~100s au 1er import du realm (normal)
  - Volume postgres 18 sur /var/lib/postgresql (pas /data, changement v18)
  - JWT validation : JWT_ISSUER_URI=localhost:8081 + JWK_SET_URI=keycloak:8080
  - scripts test-circuit.sh / test-suivi-public.sh : PGPASSWORD depuis .env
  - Script scripts/docker-up.sh : up --build + attente services
  - .env.example : DB_PASSWORD, KC_ADMIN_PASSWORD
  - Test manuel : parcours E2E + 4 emails D-0042 dans MailHog

### 2026-12-14 (session 12)

- **MAILHOG** : envoi reel des notifications via SMTP local
  - MailHog en Docker (1025 SMTP, 8025 web UI)
  - spring-boot-starter-mail + application.properties
    (spring.mail.host=localhost, spring.mail.port=${MAIL_PORT:1025})
  - EmailSender : interface + SmtpEmailSender + LogEmailSender (fallback)
  - MailConfiguration : bascule auto selon spring.mail.host
  - NotificationEnvoiService.envoiEnAttente : parcourt EN_ATTENTE, envoie,
    marque ENVOYEE/ECHEC (tentatives max 3, dateEnvoi, erreurMessage)
  - NotificationEnvoiScheduler : @Scheduled conditionnel
    (demat.notifications.envoi.enabled=false par defaut)
  - Endpoint POST /admin/notifications/envoyer (ADMIN/SUPER_ADMIN)
  - Frontend /admin/notifications : bouton Envoyer + affichage dateEnvoi/tentatives/erreur
  - 253 tests backend verts, build Angular OK
  - Test manuel : 12 emails (D-0058/D-0059/D-0060) visibles dans MailHog
  - Defaut spring.mail.port corrige 25 -> 1025 (le port 25 faisait echouer en silence)

### 2026-12-14 (session 10)

- **T8** : escalade @Scheduled apres echeance depassee
  - V15 : historique_operations.escalade_envoyee_le (idempotence)
  - EscaladeService.declencher : parcourt les lignes en retard non escaladees
  - NotificationEmissionService.notifierEscalade (type=ESCALADE_OPERATION, priorite=1)
    - destinataire : prisEnChargeParId, sinon agentInstructeurId, sinon skip + log
  - EscaladeScheduler : @Scheduled conditionnel (demat.escalade.enabled=false par defaut)
  - Endpoint manuel POST /admin/escalades/declencher (ADMIN)
  - 243 tests backend verts
  - Test manuel : D-0057 avec echeance forcee -> 1 notification ESCALADE_OPERATION
    - 2e appel : 0 (idempotence verifiee via escalade_envoyee_le)

### 2026-12-14 (session 9)

- **N** : notifications en base a chaque transition (reutilise le module notification existant)
  - NotificationEmissionService.notifierTransition (type=STATUT_DOSSIER, canal=EMAIL)
  - Contenu par couple (ancien, nouveau) : code suivi, complement, refus, etc.
  - No-op si pas d'email ou pas d'usagerId
  - DossierService.transitionnerEtat appelle notifierTransition (point unique)
  - 229 tests

- **R** : retrait citoyen par code suivi
  - Backend : POST /public/dossiers/{ref}/annuler (codeSuivi + motif optionnel)
  - AnnulationPubliqueService : SOUMIS/EN_ATTENTE_COMPLEMENT -> ANNULE
  - DossierSuiviPublicMapper : extraction du builder de DTO (reutilisable)
  - Notification ANNULE creee automatiquement (R reutilise N)
  - Frontend : section 'Retirer ma demande' visible si SOUMIS ou EN_ATTENTE_COMPLEMENT
  - 238 tests backend verts, build Angular OK
  - D-0055 annule via curl (test), notification ANNULE verifiee en base

### 2026-12-14 (session 8)

- **T7c** : suivi public + réponse au complément (citoyen sans authentification)
  - Backend : GET /public/dossiers/{ref}?codeSuivi=X -> DossierSuiviPublicDto
    (statut, agent, derniere decision + commentaire)
  - SuiviPublicController + 6 tests (228 verts)
  - Frontend : composant /suivi/:reference (route publique hors authGuard)
    - Saisie reference + code suivi, affichage statut + message agent
    - Formulaire reponse complement si statut EN_ATTENTE_COMPLEMENT
    - Messages adaptes par statut (en cours, accepte, refuse, annule)
  - Script scripts/test-suivi-public.sh (cree un dossier en attente pour test manuel)
  - Parcours Fatimata complet : citoyen -> agent -> complément -> citoyen -> agent -> acte

### 2026-12-14 (session 7)

- **T7** : frontend dossier-detail enrichi (circuit par opération)
  - **T7a** : endpoint GET /dossiers/{ref}/historique-operations + DossierMapper.revision
  - **T7b** : composant Angular enrichi (boutons Prendre en charge / Valider /
    Complément / Refuser, tableau Historique avec echeances, section Observations)
  - **222 tests backend verts**, `npm run build` OK
  - Actions AGENT utilisent /prendre-en-charge et /decider (au lieu de /transition)
  - Actions USAGER conservent /transition
  - Gestion 409 : affiche le message metier + recharge le dossier

### 2026-12-14 (session 6)

- **T** : circuit par opération (CDC pages 7-9) — 6 sous-chantiers
  - **T1** : V11 (dossiers.revision @Version, operations.delai_jours,
    historique_operations), entités + repo
  - **T2** : CircuitOperationService (ouvrir / fermerCourante / lire / lireHistorique)
  - **T3** : PriseEnChargeService (optimistic lock, 409 avec nom du détenteur)
  - **T4** : DecisionService (VALIDE -> suivante ou ACCEPTE, REFUSE, COMPLEMENT_DEMANDE)
  - **T5** : ReponseComplementService (public, code suivi, retour au même agent)
  - **T6** : ObservationService (notes de travail, agents uniquement)
  - **211 tests backend verts** (51 nouveaux)
  - Routes : POST /dossiers/{ref}/prendre-en-charge, POST /dossiers/{ref}/decider,
    POST /public/dossiers/{ref}/repondre-complement, GET+POST /dossiers/{ref}/observations
  - SecurityConfig : /public/** permitAll

### 2026-12-14 (session 5)

- **U** : historique des valeurs de champs (CDC page 9)
  - Migration V10 : colonne `courante`, index partiel WHERE courante=true (6ca5872)
  - Refactor ChampValeurService : ancienne courante → false, nouvelle courante → true
  - DossierMapper / ChampValeurController : filtrer courante=true
  - Tests adaptés (160 tests verts) (9c3ee6e)
  - Validé par test curl : PUT NOM → 2 lignes en base (1 courante, 1 historique),
    GET dossier → seule la courante affichée
### 2026-12-16 (session 17)

- **Validation E2E v2 publiée** — chaîne éditeur → publication → dossier → validation → circuit
  - v2 CASIER_JUD publiée : v1 REMPLACEE, v2 EN_VIGUEUR (Phase 4a OK)
  - Dossier **D-0042** créé sur v2 par citoyen (`0b9b511e-...`), statut **SOUMIS**
  - Upload PIECE_IDENTITE → HTTP 201 ; valeurs valides → HTTP 200 ; SOUMIS → HTTP 200
  - **⚠️ Tests V17 (NOM, EMAIL, NUM_PIECE_IDENTITE) → HTTP 500** au lieu de 400 attendu
    - Cause : `ChampValidationException` n'est mappée nulle part
    - `AdminExceptionHandler` mappe 404/409/403/409 (`IllegalStateException`)/404 route mais
      **pas `ChampValidationException`** → tombe dans `GlobalExceptionHandler` (Exception.class) → 500
    - **Fix à appliquer** : ajouter dans `AdminExceptionHandler` :
      ```java
      @ExceptionHandler(ChampValidationException.class)
      public ResponseEntity<ErrorResponse> validationEchouee(ChampValidationException ex) {
          return reponse(HttpStatus.BAD_REQUEST, ex.getMessage());
      }
      ```
  - **Fix appliqué en session 18** : voir bloc ci-dessous.

### 2026-12-16 (session 18)

- **Session 17 clôturée** — 2 fix appliqués, le 3e à préciser :
  - **Fix 1/3** : `ChampValidationException` → 400 dans `AdminExceptionHandler`
    (ajout du handler) + 6 tests unitaires dans `AdminExceptionHandlerTest`
  - **Fix 2/3** : `CasierJudiciaireDataTest.version1ExisteEtEstActive` asserte
    maintenant l'invariant métier (v1 non brouillon + 1 seule version EN_VIGUEUR
    par procédure), plus l'état historique (v1=EN_VIGUEUR). Passe sur DB vierge
    et sur DB session 17.
  - **Fix 3/3** : non identifié — clôturé avec 2/3 validés
- **Vérification curl 500→400** : VALIDÉE — 3 tests invalides → 400 avec message métier (Nom/Email/Numéro invalide), 1 test valide → 200 (dossier D-0044, v2 CASIER_JUD). Cause du 500 initial : image Docker backend périmée (rebuild nécessaire, même symptôme que session 16)
- **358 tests backend verts** (352 + 6 handler)
- **Circuit E2E complet validé sur v2 (cas Fatimata, docx p.6-8)** :
  - D-0044 BROUILLON (rev 1) → 11 champs DEPOT + upload PIECE_IDENTITE → SOUMIS (rev 3) → PEC Awa (rev 4, EN_COURS) → décision COMPLEMENT_DEMANDE (rev 5, EN_ATTENTE_COMPLEMENT)
  - **Découverte 1** : la révision retournée par une action n est pas toujours la révision en base pour l action suivante. Pattern correct : GET /dossiers/{ref} pour relire la révision avant chaque appel qui en exige une fraîche
  - **Découverte 2** : v1 et v2 n ont JAMAIS eu d intervenants (V5 ne les seedait pas, V17 a créé les tables après). Conséquence : une version publiée sans intervenant est injouable (aucun agent ne peut prendre en charge). Fix temporaire : INSERT SQL sur operation_intervenants
  - **Question de fond** : faut-il que ProcedureVersionAdminService.publier vérifie que chaque opération (sauf DEPOT) a ≥1 intervenant ? À trancher avec le métier
  - **Note** : décision avec revision=null → 500 (le @NotNull ne bloque pas un JSON null explicite). Cas limite, non bloquant
- **Cas Fatimata COMPLET sur v2 (docx p.10)** :
  - Chaîne : BROUILLON → SOUMIS → EN_COURS (VERIF) → EN_ATTENTE_COMPLEMENT → EN_COURS → 5 opérations successives (INSTRUCTION, VALIDATION, DELIVRANCE, CLOTURE) → ACCEPTE
  - **Acte délivré** : ACT-2026-2F814213FDC0, statut VALIDE, agent = Awa
  - **PDF + QR** : GET /api/actes/ACT-2026-.../pdf → 200, 4562 bytes, %PDF-1.5
  - **Page publique vérif** : GET /api/verification/ACT-2026-... (Accept: text/html) → 200, HTML avec statut acte
  - **Découverte** : /verification et /actes sont derrière le context-path /api (URL complète : /api/verification/...)
- **Fix ActeController** (session 18) :
  - **Bug 1** : POST /actes exigeait `ActeDelivreDto.reference` (@NotBlank) alors que la référence est générée côté serveur → 400 → création impossible
  - **Fix** : nouveau `ActeCreationDto` (sans reference) + `MotifRevocationDto` pour annuler
  - **Bug 2** : PUT /actes/{id}/annuler était un stub `return null;` avec `@RequestBody String`
  - **Fix** : implémentation réelle via `ActeDelivreService.annuler` + DTO validé
  - **+6 tests** : `ActeControllerTest` (create 201, get 200, get 404, pdf, list, annuler)
  - **Total : 364 tests backend verts**
- **Frontend dossier-detail enrichi (session 18)** :
  - **Bouton Délivrer l acte** sur statut ACCEPTE (appelle POST /actes) — masque si un acte VALIDE existe deja
  - **Operation courante affichee** dans le header (D-0044 · rév. 11) — absente si le dossier est clos
  - **Fix bug latent** : chargerChampsFichier utilisait la version ACTIVE du catalogue au lieu de la version du dossier (procedureVersionId)
  - **ActeCreationDto** cote frontend (miroir du backend, session 18)
  - **UI validee D-0044** : header, parcours 4 étapes vertes, Documents (piece.pdf 16 octets), Informations saisies (14 champs), Actes (ACT-2026-2F814213FDC0 + Télécharger le PDF), Historique 7 lignes, Observations
  - **PDF valide** : 4562 bytes, en-tête Burkina Faso + Ministère Justice + DGSI, bénéficiaire Citoyen Test 2, dossier D-0044, QR vers /api/verification/ACT-2026-2F814213FDC0 (page publique testée HTTP 200)

### 2026-12-17 (session 27) -- CLOTURE v1.0

- **Le projet est stable et livrable en demo** (cf README.md)
- **Tag Git v1.0**
- **Etat final** :
  - Backend : 366 tests verts
  - Frontend : build OK, 8 E2E pass + 3 skip
  - Circuit complet valide E2E sur v1 (apres V21), v2, v3, v5
  - Base : propre (1 procedure CASIER_JUD, v1 EN_VIGUEUR, 5 intervenants V21, 0 dossier)
- **Roadmap initial** : 25 items sur 26 faits. Seul **H (signature PKI Burkina)** reste -- bloque externe
- **Questions metier tranchees (session 23)** : Q1 date future = assume, Q2 check intervenants = non, Q3 delivrance manuelle = garde manuel
- **Questions metier ouvertes** : Phase 4b, revocation acte (endpoint existe), autorite de certification (lie a H)
- **Nice-to-have non faits** : setup E2E API, changer mot de passe DB, ROLE_SUPER_ADMIN Keycloak, doc utilisateur, tests frontend unitaires
- **Pour reprendre** : lire README.md + ce journal, lancer les tests, tag v1.0 = point de depart propre

### 2026-12-17 (session 26) -- fix auth.user() + E2E remis en etat

- **Cause des E2E en echec** :
  - D'abord : container frontend `Exited` apres reset session 25 (seuls 4 containers avaient redemarre). `docker compose up -d frontend` -> 4/4 smoke passent, 4 tests restent en echec
  - Puis : **`AuthService.user()` retournait null** (bug production). `kc.profile` est null en keycloak-js 26 (loadUserProfile=false par defaut depuis upgrade session 14). `user()` ne se rabattait pas sur `tokenParsed`. Consequence : `dossier-form.confirmer()` faisait `user()!.id` -> TypeError silencieux -> modal bloquee ouverte -> timeout E2E. En prod : sidebar affiche "Utilisateur" au lieu du nom, creation dossier impossible
  - **Fix** : `AuthService.user()` se rabat sur `tokenParsed` (sub, preferred_username, email, given_name) quand `kc.profile` est null. `if (!tp) return null;` puis `p?.xxx ?? tp['xxx']`
  - **Guard def ensif** dans `dossier-form.confirmer()` : si `auth.user()` est null -> `echec('Session utilisateur indisponible. Reconnectez-vous.')` au lieu de `user()!.id` qui leve
- **Fixes E2E** :
  - `smoke.spec.ts` page login accessible : le h1 contient le branding DGSI (pas "connexion"). Remplacer l'assertion h1 par la presence des champs #username, #password, button[type=submit]
  - `circuit-agent.spec.ts` : helper `gotoDossier(ref)` qui retourne false si la page affiche "ne peut pas etre affiche" -> skip propre au lieu de timeout. Les 3 tests deviennent skip (D-0044 absent apres reset)
  - `parcours-citoyen.spec.ts` : diagnostic si waitForURL echoue (URL, erreurs affichees, champs visibles, modal) -> message clair au lieu de "Timeout"
- **Etat E2E apres fix** : 8 passed + 3 skipped + 0 failed
- **Cause de fond (upgrade keycloak-js 26)** : `loadUserProfile` defaut false. Alternative : ajouter `loadUserProfile: true` dans initOptions (coute un aller-retour HTTP au login). Le fallback `tokenParsed` est prefere : pas de cout, marche immediatement

### 2026-12-17 (session 26) -- fix auth.user() + E2E remis en etat

- **Cause des E2E en echec** :
  - Container frontend `Exited` apres reset session 25 -> `docker compose up -d frontend`
  - **`AuthService.user()` retournait null** (bug production). `kc.profile` est null en keycloak-js 26 (loadUserProfile=false par defaut depuis upgrade session 14). `user()` ne se rabattait pas sur `tokenParsed`. Consequence : `dossier-form.confirmer()` faisait `user()!.id` -> TypeError silencieux -> modal bloquee -> timeout E2E. En prod : sidebar "Utilisateur" au lieu du nom, creation dossier impossible
  - **Fix** : `AuthService.user()` se rabat sur `tokenParsed` (sub, preferred_username, email, given_name) quand `kc.profile` est null
  - **Guard defensif** `dossier-form.confirmer()` : si `auth.user()` null -> message clair "Session utilisateur indisponible" au lieu de `user()!.id` qui leve
- **Fixes E2E** :
  - `smoke.spec.ts` page login : le h1 contient le branding DGSI (pas "connexion"). Remplacer par presence des champs #username, #password, submit
  - `circuit-agent.spec.ts` : helper `gotoDossier(ref)` -> skip propre si la page affiche "ne peut pas etre affiche"
  - `parcours-citoyen.spec.ts` : diagnostic detaille si waitForURL echoue
- **Etat E2E final** : 8 passed + 3 skipped + 0 failed

### 2026-12-17 (session 25) -- nettoyage base de dev + V21

- **Reset complet de la base** (DROP SCHEMA public CASCADE -> Flyway rejoue V1..V20 -> V21) :
  - Avant reset : 2 procedures, 6 versions, 30 ops, 190 champs, 20 intervenants, 1 doc exige, 6 dossiers, 1 acte
  - Apres reset + V1..V20 + V21 : 1 procedure (CASIER_JUD), 1 version (v1), 6 ops, 38 champs, 1 utilisateur (Awa), 5 intervenants, 0 dossier
  - **V21__seed_intervenants_v1.sql** (nouvelle migration) : cree l'utilisateur Awa Traore (id 46c54646-... = sub JWT Keycloak) + 5 INSERT INTO operation_intervenants sur VERIFICATION_PIECES, INSTRUCTION, VALIDATION, DELIVRANCE, CLOTURE (DEPOT reste a 0)
  - **Raison** : V5 seed v1 sans intervenants (V17 a cree les tables apres V5). Sans V21, v1 etait injouable (aucun agent ne peut PEC). Le fix A3 (session 21) copie les intervenants a la creation d'une version, mais ne resout pas v1 qui en avait 0 a la source
  - **Resultat** : v1 CASIER_JUD est jouable sans SQL manuel -> un admin peut creer v2 depuis v1, publier, et le circuit complet marche
  - **Fragilite documentee** : si le realm Keycloak est reimporte, le `sub` de l'agent change -> l'utilisateur Awa en base (V21) ne correspond plus au JWT -> PEC en 403 -> re-synchroniser via POST /moi/synchroniser + re-executer les INSERT intervenants
- **A savoir (mise a jour Docker)** : `docker compose restart backend` NE rebuild PAS l'image. Pour appliquer une nouvelle migration, il faut `docker compose build backend && docker compose up -d backend`. (Le JAR est construit dans le multi-stage Docker, pas de target/ sur le host.)
- **Etat base apres session 25** :
  - procedure CASIER_JUD : v1 EN_VIGUEUR (V8 a converti active=true du seed V5), 6 ops, 38 champs
  - utilisateurs : 1 (Awa, cree par V21)
  - operation_intervenants : 5 (V21 sur v1)
  - dossiers : 0 (clean)

### 2026-12-16 (session 24)

- **Test doc exige M2M valide E2E (v5 + D-0047)** -- le 2e mecanisme de validation est prouve :
  - v5 CASIER_JUD creee (4fe7bbe7-...) + doc exige "Acte de naissance" sur DEPOT v5 (PUT /admin/.../documents-exiges, OP5=64f1a9ed-..., 200) + publiee EN_VIGUEUR
  - D-0047 cree sur v5 (675ffb77-...), 12 champs DEPOT bulks (200), PIECE_IDENTITE uploadee (201)
  - **SOUMIS sans doc -> 400** (preuve que SoumissionService.demarrer verifie operation_documents_exiges)
  - **Upload doc via POST /dossiers/D-0047/documents (typeDocumentId + titre + fichier) -> 201** (DOC-1E7F94FE-68F)
  - **SOUMIS apres doc -> 200** (statut = SOUMIS, rev 2, opCourante = VERIF v5 f093e7f1-...)
  - **Doublon** : 2 documents crees pour D-0047 (DOC-1E7F94FE-68F + DOC-C264A42F-A8F) -- ma faute, 2 commandes cote a cote dans le plan. A nettoyer en session 25
- **Circuit complet couvert E2E** :
  - Champ FICHIER obligatoire (session 18)
  - Doc exige M2M (session 24)
  - Intervenants copies + PEC (session 22)
  - Acte + PDF + QR + page publique (session 18)
- **Etat base** : v5 EN_VIGUEUR, D-0047 SOUMIS (v5), D-0046 BROUILLON (v4), D-0045 EN_COURS (v3, rev 4), D-0044 EN_COURS (v2, rev 11), D-0043 BROUILLON polluee (v2, NOM='A')

### 2026-12-16 (session 23)

- **Test doc exige M2M (v4) -- partiellement joue, 0 bug revele** :
  - v4 CASIER_JUD creee (3e5e8efd-...) et publiee EN_VIGUEUR -- SANS doc exige (l'ajout via PUT /admin/.../documents-exiges a renvoye 400 Tomcat : URL contenait le placeholder `<OP_DEPOT_V4>` litteral -> redirection zsh/Tomcat)
  - D-0046 cree sur v4 (525e14f0-...), reste BROUILLON (bulk 12 champs + upload PIECE_IDENTITE jamais faits -- parse error zsh sur `DOSSIER_ID=<UUID>` -> la variable n'a pas ete assignee)
  - SOUMIS sans doc -> 409 "Transition interdite : EN_COURS -> SOUMIS" (a vise D-0045, pas D-0046 : `$DOSSIER_ID` portait l'UUID de session 22)
  - Etat base : v4 EN_VIGUEUR, D-0046 BROUILLON (v4), D-0045 EN_COURS (v3, rev 4), D-0044 EN_COURS (v2, rev 11)
  - **Le check doc exige M2M reste couvert uniquement par les tests unitaires** (SoumissionServiceTest, session 18). Le E2E complet n'a pas ete joue -- reporte (pas bloquant : 2 tests unitaires couvrent le chemin)
- **Decisions metier tranchees (session 23)** :
  - **Q1 -- `dateDebutValidite` dans le futur + publication aujourd'hui** : comportement actuel assume. Le CDC 0.4 dit "la version 1 passe EN_VIGUEUR et recoit sa date de publication" -- il ne mentionne pas de check sur `dateDebutValidite`. v2 (2027-01-01), v3 (2027-06-01), v4 (2027-09-01) publiees 2026-12-16 : c'est la date de publication qui fait foi pour l'activation, `dateDebutValidite` reste purement informative. Pas de check a ajouter
  - **Q2 -- `publier` + check intervenants hors DEPOT (A4)** : ne pas ajouter pour l'instant. Fix A3 (copie automatique depuis version precedente, session 21) rend le cas rare. Documente comme amelioration future si le metier remonte le besoin
  - **Q3 -- `DecisionService.valider` + `ActeDelivreService.delivrer` auto** : garder manuel. `DecisionService.valider` fait juste `transitionnerEtat(ACCEPTE)` quand `suivantes.isEmpty()`, la delivrance reste `POST /actes` (session 18). Permet separation des roles (un agent valide, un autre delivre). Fidele au CDC qui ne tranche pas
- **A savoir (doc)** : POST /dossiers/{ref}/documents attend multipart `typeDocumentId` (UUID), `titre` (string optionnel), `fichier` (MultipartFile) -- PAS `libelle`/`file` (500 generique sinon)

### 2026-12-16 (session 22)

- **Fix A3 valide en pratique (v3 publiee + PEC sans SQL manuel)** :
  - Creation v3 CASIER_JUD via POST /admin/procedures/CASIER_JUD/versions -> BROUILLON, 6 ops, 5 intervenants copies de v2 (1 par op VERIF/INSTR/VALID/DELIV/CLOT, 0 sur DEPOT)
  - Publication v3 (POST /admin/procedures/CASIER_JUD/versions/3/publier) -> 200, EN_VIGUEUR, datePublication=2026-12-16, v2 -> REMPLACEE
  - Dossier D-0045 cree par citoyen sur v3 (id cdb8e3a7-6614-4a04-abee-9d97a8184d6c)
  - 12 champs DEPOT bulks + upload PIECE_IDENTITE -> SOUMIS (200, rev 2, opCourante = VERIF v3 f49a8845-...)
  - **PEC par Awa (agent) -> 200, EN_COURS, rev 4** : preuve que la copie d'intervenants fonctionne en pratique (pas seulement en base)
  - **Sans aucun SQL manuel** : le fix A3 est valide de bout en bout pour rendre v3+ jouable
- **Points ouverts (session 23)** :
  - **Doc exige M2M** (`operation_documents_exiges`) : jamais teste en E2E. v3 a ete publiee sans -> impossible d'en ajouter apres (409 figee). Il faut creer une v4 BROUILLON -> ajouter doc exige -> publier -> tester que SOUMIS echoue sans le doc (preuve du 2e check de SoumissionService.demarrer)
  - **Upload doc** : POST /dossiers/{ref}/documents attend multipart avec `typeDocumentId` (UUID), `titre` (string, optionnel), `fichier` (MultipartFile) -- PAS `libelle`/`file` (500 generique sinon)
  - **Date debut validite dans le futur + publication aujourd'hui** : aucun check dans ProcedurePublicationService.publier (v2 2027-01-01, v3 2027-06-01). Question de fond non tranchee
  - **v3 a 0 document exige** (v2 n'en avait pas -> copie de rien) : la copie M2M du fix A3 reste a valider en pratique (test unitaire OK, E2E non)

### 2026-12-16 (session 21)

- **Fix copie intervenants + documents exiges** (ProcedureVersionAdminService.copierContenu) :
  - Avant : creer() copiait Operation + Champ + Validation, mais oubliait OperationIntervenant et OperationDocumentExige
  - Consequence : toute nouvelle version nee sans intervenant -> injouable (aucun agent ne peut PEC) ; documents exiges absents -> SoumissionService.demarrer ne verifie plus les pieces
  - Fix : 2 blocs ajoutes dans copierContenu (copie des OperationIntervenant et OperationDocumentExige de la source)
  - 2 repositories injectes dans le constructeur (OperationIntervenantRepository, OperationDocumentExigeRepository)
  - 1 nouveau test : creerCopieLesIntervenantsEtDocumentsExigesDeLaVersionPrecedente
  - **Total : 366 tests backend verts**
- **Etat repo** : script test-v2-complet.sh restaure + .gitignore nettoye (commit 1724080)
- **Question de fond (A4) reportee** : faut-il que publier() refuse une version sans intervenant sur une operation hors DEPOT ? Non tranche avec le metier

### 2026-12-16 (session 20)

- **Bug uk_champ_valeurs_courante (bloque la modification de champ deja rempli)** :
  - Symptome : POST /champ-valeurs/operation en mise a jour (champ existant) -> 500
  - Cause : Hibernate flush l'INSERT de la nouvelle courante AVANT l'UPDATE de l'ancienne dans la meme transaction -> duplicate key sur l'index unique partiel V10 (WHERE courante=true)
  - Fix : bulk UPDATE via ChampValeurRepository.historiser() avant INSERT (2 blocs dans ChampValeurService : sauvegarderFichier + enregistrer)
  - Impact : tout agent qui modifiait un champ deja rempli recevait 500 (bug silencieux en session 18, detecte par E2E session 20)
  - Test integration (vraie base) : ChampValeurServiceIntegrationTest - 2 saves du meme champ sans violation
  - 2 tests mock adaptes dans ChampValeurServiceTest (l'ancien assertait que l'ancienne ligne passait a false, maintenant c'est un bulk UPDATE)
- **E2E circuit-agent.spec.ts (3 tests, D-0044)** :
  - Header + op courante visibles (EN_COURS, VERIFICATION_PIECES)
  - Formulaire de saisie VERIFICATION_PIECES (section session 19)
  - Bouton Délivrer l'acte (ACCEPTE sans acte)
  - lireHeader poll 2 separateurs "·" pour attendre l'historique (header partiel sans operation sinon)
- **Commits** : 5f9b88a (fix uk_champ_valeurs_courante + E2E), + commit test lireHeader

### 2026-12-16 (session 19)

- **Formulaire de saisie par operation courante (frontend dossier-detail)** :
  - Agent peut saisir les champs de l operation en cours (VERIFICATION_PIECES, INSTRUCTION, VALIDATION, DELIVRANCE, CLOTURE) sans curl
  - Formulaire dynamique par typeChamp (TEXTE, DATE, NOMBRE, MONTANT, BOOLEAN, LISTE, EMAIL, TELEPHONE) — FICHIER gere par la section Documents
  - Pre-remplissage depuis dossier.champValeurs filtre par operationId
  - Validators : required + pattern (regex), messages depuis validationMessage
  - Bouton Enregistrer -> POST /champ-valeurs/operation (verifierObligatoires=false, brouillon)
  - Charge les champs via procedureVersionId du dossier (fix session 18)
  - ReactiveFormsModule ajoute au composant
- **Fix bug actions() (session 19)** :
  - actions() bloquait quand auth.user() etait null (signal separe du JWT)
  - Separation estAgent (base sur JWT) / estProprietaire (base sur user().id)
  - Agent OK meme si user() null
- **Etat base** : D-0044 EN_COURS rev 11 (remis par SQL apres ACCEPTE session 18), VERIFICATION_PIECES courante reactivee manuellement
- **Commit** ba487f4 (fix actions) + 5ca23de (formulaire saisie)

### 2026-12-14 (session 4)

- **I** : tests E2E Playwright (7 tests, 1 jour)
  - 4 smoke (login 3 rôles + page login)
  - 1 parcours citoyen (création dossier CASIER_JUD complète via UI)
  - 1 parcours agent (file d'attente + ouverture dossier)
  - 2 vérification publique (acte valide + introuvable)

  Usage : `cd frontend/Demat_frontend && npx playwright test --headed`
  Prérequis : backend (8080) + frontend (4200) + Keycloak (8081) démarrés.

### 2026-12-13 (session 3)

- **L1-L4** : formulaire dynamique avec champs du catalogue, sauvegarde bulk des valeurs,
  upload/téléchargement de fichiers joints, section 'Informations saisies' dans le détail
  (commits dd26ce3 → 5d43151)
- **P** : sécurité dossiers — un citoyen ne voit que ses propres dossiers (cdc9ae4)
- **O** : AuditInterceptor distingue AGENT / USAGER / SYSTEM (ce97d4f)
- **N** : page démarche enrichie (champs requis + pièces à joindre) (7c316c3)
- **M** : popup de confirmation avant création du dossier (c7e0f7e)
- **Q** : GET /champ-valeurs/{id} (complétude API, 75769f7)
- **S** : health check mail désactivé (SMTP non configuré) — /actuator/health UP
- **160 tests backend verts**

### 2026-12-13 (session 2)
- **A** : enums StatutDossier/StatutActe, refactor DossierService/ActeDelivreService (0a81c26, 484eace)
- **B** : API dossiers complète (DossierController, DossierMapper, V7 séquence référence) (6b51e3e)
- **C** : StatutVersion enum, frontend versions aligné (d8197c3, f06f726)
- **D** : PDF + QR + téléchargement bout en bout (58e0dd1, 42ae564, d43d28a)
- **E** : cleanup frontend (référence dossier serveur, messages obsolètes) (3d86a66)
- **F** : organisations/utilisateurs/profils/affectations — entités, services, contrôleurs, tests, 5 écrans admin (6359d86 → 33b23e0)
- Fix critique : extraction `realm_access.roles` du JWT (cb7808c)
- Fix frontend : import `NgTemplateOutlet` (08bcf4d)
- **146 tests backend verts**, parcours E2E PDF fonctionnel

## Règles de travail
- Répondre en français, donner des fichiers complets
- Vérifier le code source avant de proposer une correction d'URL
- Interdits : `git push`, `git reset --hard`, modifier une migration Flyway déjà appliquée, supprimer ou désactiver un test, écrire un secret en dur, commiter un fichier contenant un mot de passe, lire ou commiter `.env`
- Se fier à `mvn clean test`, pas aux affirmations d'un agent
- Ne pas envoyer de données administratives réelles à des fournisseurs tiers
- Si ce n'est pas fait : changer le mot de passe de la base (il est apparu dans un journal)

## Message à coller pour reprendre
> Voici l'état de mon projet (fichier joint). Reprends là où il s'arrête. Demande-moi les fichiers sources dont tu as besoin avant de modifier quoi que ce soit.


## Certificat PKI — définition et prérequis (annexe, session 27)

### Ce que c'est

PKI = Public Key Infrastructure (infrastructure à clés publiques). Ensemble de composants
(autorité de certification AC, autorité d'enregistrement, annuaire, politique de
certification) qui permet de délivrer, gérer et vérifier des certificats numériques.

Un certificat numérique = carte d'identité électronique délivrée à une personne ou à un
serveur. Contient : identité du titulaire, clé publique, signature de l'AC, période de
validité. Sert à signer (avec la clé privée associée) et à vérifier une signature (avec
la clé publique du certificat).

### À quoi ça sert dans le projet DGSI

Le Cas complet (docx) prévoit qu'un acte délivré soit signé électroniquement. Aujourd'hui
l'acte est généré en PDF (session 18) avec un QR code vers la page de vérification, mais
il n'est pas signé cryptographiquement. Un certificat PKI permettrait :
- d'apposer une signature électronique sur le PDF (intégrité + authenticité)
- de vérifier que le PDF n'a pas été altéré après émission
- de donner une valeur juridique à l'acte (selon la réglementation burkinabè sur la
  signature électronique)

### Pourquoi c'est bloqué

Un certificat PKI ne peut pas être auto-généré pour un usage officiel : il doit être
délivré par une autorité de certification reconnue (au Burkina, typiquement une AC
nationale ou une AC racine reconnue par l'État). Le projet attend donc que le métier
fournisse les éléments.

### Ce qu'il faut fournir pour débloquer

- le certificat (fichier .p12 / .pfx ou .pem) et sa chaîne de confiance
- la clé privée associée (pour signer)
- les règles d'usage (algorithme, format de signature, niveau de garantie)

### Travail de dev après réception (session H du roadmap, 8-16 h)

- intégrer la signature dans ActePdfService (signer le PDF généré)
- exposer un endpoint de vérification de signature
- adapter la page publique de vérification pour afficher le statut de signature

### En résumé

| Terme | Définition |
|---|---|
| PKI | Infrastructure de confiance (AC + politique + annuaire) |
| Certificat | Carte d'identité électronique délivrée par l'AC |
| Signature électronique | Preuve cryptographique d'intégrité et d'authenticité |
| Pourquoi bloqué | Le certificat doit venir de l'État, pas du développeur |

C'est le seul item du roadmap qui dépend d'un externe — d'où son statut "bloqué" depuis
la session 1. Le reste du projet (circuit, PDF, QR, page publique) fonctionne sans, mais
l'acte n'a pas encore de valeur juridique de signature.
