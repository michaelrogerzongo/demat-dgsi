# PLAN — Développement plateforme dématérialisation DGSI

## Étapes réalisées ✅

| Étape | Description | Commit |
|-------|-------------|--------|
| 1 | Config `application.properties` (DB, Flyway, Security, Mail, Actuator) | 35ad104 |
| 2 | Catalogue : Procedure, ProcedureVersion, Operation, Champ + V2 | 35ad104 |
| 3 | Runtime : Dossier, ChampValeur, HistoriqueEtat + V3/V4 (immutable) | 35ad104 |
| 4 | Sorties/Traçabilité : ActeDelivre, Audit (INSERT ONLY), Notification + V4 | 35ad104 |

---

## Étapes restantes 📋

### 5. Données de référence — Casier judiciaire (phases 0 à 5)
**Découpée en sous-étapes :**

| Sous-étape | Description | Livrable |
|------------|-------------|----------|
| 5.1 | Migration V5 : données procédure « Casier Judiciaire » (code, libellé, version 1, dates validité) | `V5__data_casier_judiciaire.sql` |
| 5.2 | Migration V5b : opérations phases 0→5 (DÉPÔT, VÉRIFICATION, INSTRUCTION, VALIDATION, DÉLIVRANCE, CLÔTURE) | même migration |
| 5.3 | Migration V5c : champs par opération (identité, adresse, pièces, motif, décision, acte) | même migration |
| 5.4 | Test d'intégration : création dossier casier via catalogue chargé | `CasierJudiciaireDataTest.java` |

---

### 6. Services métier (couche service + repositories)
**Découpée en sous-étapes :**

| Sous-étape | Description | Livrable |
|------------|-------------|----------|
| 6.1 | Repositories Spring Data : `ProcedureRepository`, `ProcedureVersionRepository`, `OperationRepository`, `ChampRepository`, `DossierRepository`, `ChampValeurRepository`, `HistoriqueEtatRepository`, `ActeDelivreRepository`, `AuditRepository`, `NotificationRepository` | `*Repository.java` (10 fichiers) |
| 6.2 | Service `CatalogueService` : lecture procédures/versions/opérations/champs (cacheable) | `CatalogueService.java` |
| 6.3 | Service `DossierService` : dépôt, consultation, transitions d'état (BROUILLON→EN_COURS→EN_INSTRUCTION→VALIDE/REJETE→CLOTURE) | `DossierService.java` |
| 6.4 | Service `ChampValeurService` : sauvegarde/lecture valeurs par opération, validation regex/type | `ChampValeurService.java` |
| 6.5 | Service `HistoriqueService` : écriture immutable transitions + consultation | `HistoriqueService.java` |
| 6.6 | Service `AuditService` : écriture immutable (toutes entités), consultation par entité/auteur/date | `AuditService.java` |
| 6.7 | Service `ActeService` : génération acte (PDF/JSON), délivrance, annulation | `ActeService.java` |
| 6.8 | Service `NotificationService` : envoi multi-canal, retry, file d'attente | `NotificationService.java` |
| 6.9 | Tests unitaires services (Mockito) | `*ServiceTest.java` |

---

### 7. API REST + Validation + Sécurité
**Découpée en sous-étapes :**

| Sous-étape | Description | Livrable |
|------------|-------------|----------|
| 7.1 | DTOs request/response : `ProcedureDto`, `OperationDto`, `ChampDto`, `DossierCreateDto`, `DossierDto`, `ChampValeurDto`, `TransitionEtatDto`, `ActeDelivreDto`, `NotificationDto` | `dto/` package |
| 7.2 | Controllers REST : `CatalogueController`, `DossierController`, `ChampValeurController`, `ActeController`, `NotificationController` | `controller/` package |
| 7.3 | Validation Bean (JSR-303) : `@Valid` sur DTOs, validateurs custom (regex, type champ, transitions autorisées) | `validation/` package |
| 7.4 | Exception handling global : `@ControllerAdvice`, codes erreur standardisés, mapping HTTP | `GlobalExceptionHandler.java` |
| 7.5 | Security config : OAuth2 Resource Server (JWT), rôles ADMIN/AGENT/USAGER, `@PreAuthorize` sur endpoints | `SecurityConfig.java` |
| 7.6 | Filtres audit automatique : intercepteur qui log chaque requête mutante dans table `audits` | `AuditInterceptor.java` |
| 7.7 | Tests d'intégration REST (@SpringBootTest + Testcontainers) | `*ControllerIT.java` |

---

### 8. Frontend Angular (style SaaS moderne)
**Découpée en sous-étapes :**

| Sous-étape | Description | Livrable |
|------------|-------------|----------|
| 8.1 | Projet Angular 18+ : setup, Tailwind CSS, composants UI (Button, Input, Select, Table, Modal, Toast, Badge, Stepper) | `frontend/` scaffold |
| 8.2 | Auth : login Keycloak/OIDC, guards, interceptors token, refresh silencieux | `auth/` module |
| 8.3 | Layout SaaS : sidebar navigation, header user/header notifications, responsive, dark mode | `layout/` module |
| 8.4 | Catalogue UI : liste procédures, détail version, arbre opérations/champs (admin) | `catalogue/` module |
| 8.5 | Espace usager : mes dossiers (table + filtres), création dossier (stepper par opérations), suivi état | `dossiers/` module |
| 8.6 | Formulaire dynamique : rendu champs selon `Champ.typeChamp` + validation temps réel | `form-dynamic/` composants |
| 8.7 | Espace agent : file d'attente dossiers assignés, instruction (validation/rejet), délivrance acte | `agent/` module |
| 8.8 | Admin : gestion procédures/versions/opérations/champs (CRUD), monitoring audit/notifications | `admin/` module |
| 8.9 | Tests E2E Cypress : scénarios dépôt→instruction→délivrance casier judiciaire | `cypress/e2e/` |

---

### 9. Tests E2E, CI, Déploiement
**Découpée en sous-étapes :**

| Sous-étape | Description | Livrable |
|------------|-------------|----------|
| 9.1 | Pipeline CI GitHub Actions : build, test, testcontainers, build Docker, scan sécurité | `.github/workflows/ci.yml` |
| 9.2 | Testcontainers PostgreSQL pour tests d'intégration backend | config dans `pom.xml` / `application-test.properties` |
| 9.3 | Cypress E2E dans CI (frontend + backend démarré) | `.github/workflows/e2e.yml` |
| 9.4 | Dockerfile multi-stage (backend + frontend nginx) | `Dockerfile`, `docker-compose.yml` |
| 9.5 | Helm charts / K8s manifests : Deployment, Service, Ingress, ConfigMap, Secret | `k8s/` |
| 9.6 | Environnements : dev, staging, prod (namespaces, values) | `k8s/overlays/` |
| 9.7 | Observabilité : Prometheus/Grafana (metrics Spring Actuator), Loki (logs), Tempo (traces) | `monitoring/` |
| 9.8 | Runbook : déploiement, rollback, migration Flyway, rotation secrets | `docs/RUNBOOK.md` |

---

## Règles de validation (rappel CLAUDE.md)

À la fin de **chaque** sous-étape :
1. `mvn test` (backend) / `npm test` + `npx cypress run` (frontend)
2. Démarrage app (`mvn spring-boot:run` / `npm run dev`) → vérifier Flyway/startup → arrêter
3. `git add .` → `git commit -m "Etape X.Y : description"`
4. Cocher dans ce PLAN.md → attendre validation utilisateur

**Interdits** : push, reset --hard, modifier migration appliquée, désactiver test, secret en dur, lire/commiter `.env`.

---

## Prochaine action immédiate

**Étape 5.1** : Migration V5 données casier judiciaire (procédure, version 1, opérations phases 0-5, champs).

Validation pour commencer ? ✅
- [x] Étape 5 (5.1 à 5.4) : données casier judiciaire, V5 appliquée, 11 tests OK
- [x] 6.1 Repositories (10)
- [x] 6.2 CatalogueService
- [x] 6.3 DossierService (transitions d'état)
- [x] 6.4 ChampValeurService
- [x] 6.5 HistoriqueService
- [x] 6.6 AuditService
- [ ] 6.7 ActeService  <- prochaine

- [x] Profils 1 : profils métier appliqués aux dossiers et aux actes (HabilitationService, V22, comptes désactivés bloqués)
- [x] Profils 2 : rôles du rapport Deliacte (nomination en cascade, administration limitée à son organisation, lecture des dossiers par périmètre)
- [x] Design : refonte complète de l'interface (couleurs DGSI, navigation selon le profil, téléphone)
- [x] Versions automatiques : version 0 à la création, nouvelle version à chaque modification, ancienne archivée à la publication (V23)
- [x] Thème vert du rapport (#006600)
- [x] Champs et opérations : bouton « Ajouter une opération » visible, champs ajoutés par opération, cases à cocher à plusieurs valeurs
- [x] Opérations en tableau : clic sur une opération pour voir ses champs et en ajouter
- [x] Agents intervenants : association depuis l'opération, possible aussi après publication, valable pour toutes les versions
- [x] Super admin : place un agent simple dans une organisation, en plus de l'administrateur
- [x] Un seul rôle par organisation : agent simple ou administrateur, jamais les deux
- [x] Manager de procédure : rôle donné même sans procédure ; seuls les managers sont proposés pour une procédure
- [x] Organisations : liste en tableau, titres des formulaires corrigés
- [x] Accueil public : procédures publiées visibles sans connexion, connexion demandée pour faire la demande
- [x] Accueil : photo du Monument des Héros nationaux (CC0), en-tête blanc, bouton Rechercher
- [x] Suivi public : le numéro du dossier suffit pour voir l'état ; le détail et les actions restent protégés par le code
- [x] Délivrance des actes : document par procédure, acte créé par l'opération de délivrance, liste « Actes à délivrer », e-mail au citoyen, annulation avec motif
- [x] Modèles Word : liste par organisation, choix par procédure (administrateur ou manager), remplissage et PDF à la délivrance, procédures sans document
- [x] Fiche utilisateur : le super admin choisit l'organisation et le rôle dans deux listes, avec le tableau des rôles attribués
- [x] Acte final automatique : créé et rempli à la dernière validation si le modèle est prêt, téléchargeable par le citoyen
- [x] Modèles Word : les codes écrits ${CODE}, comme dans l'ancien Deliacte, sont acceptés
- [x] Choix du modèle : enregistré dès la sélection, procédure choisie au chargement, modèle utilisé affiché clairement
- [x] Mes dossiers (citoyen) : filtre par statut avec compteurs, 10 dossiers par page, plus récents en premier
- [x] Dossier refusé : aucun fichier téléchargeable ; pièces jointes réservées aux personnes ayant accès au dossier
- [x] Utilisateurs : administrateurs et managers ne voient et ne nomment que les agents de leur organisation
- [x] Complément : la réponse du citoyen rouvre l'opération chez l'agent ; V26 répare les dossiers déjà bloqués
- [x] Design espace citoyen : accueil avec chiffres clés, liste des dossiers alignée, cartes de démarches communes à l'accueil et au catalogue
- [x] Formulaires : mise en page automatique selon les champs de chaque procédure (demande, traitement par l'agent, correction), sans réglage
- [x] Lisibilité : titres plus grands et plus gras, contrastes renforcés, champs et formulaires plus larges sur toutes les pages
- [x] Formulaire de demande : tailles réduites, en-tête, icônes par bloc et progression des champs obligatoires
- [x] Listes déroulantes : filtre de recherche automatique dans toute l'application
- [x] Page d'un dossier : réponses rangées par opération, documents en liste, historique en frise
- [x] Mes dossiers : icônes d'état, étape en toutes lettres, actions attendues mises en avant et recherche
- [x] Notifications : accents corrigés (V29 pour les anciennes), page au même design, filtre « Non lues »
- [x] Modèles de documents : liste en premier avec recherche et filtre, ajout à la demande avec zone de dépôt
- [x] Versions d’une procédure : en-tête avec état, opérations en parcours numéroté, document délivré et versions réorganisés
- [x] Procédures : liste avec état, recherche, onglet « Toutes » et manager manquant signalé
- [x] Atelier des modèles : document élargi, modèles en liste avec recherche, commandes regroupées, variables déjà placées cochées
- [x] Modifier / Nouvelle procédure : en-tête, champs regroupés en deux blocs, erreurs repérées
