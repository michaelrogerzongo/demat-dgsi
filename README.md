# PROJET_DEMAT_DGSI

Dématérialisation des procédures administratives (DGSI, Burkina Faso).

## État v1.0 (2026-12-17)

Projet stable et livrable en démo.

- Backend : 366 tests verts
- Frontend : build OK, E2E Playwright 8 pass + 3 skip
- Circuit complet validé E2E (création -> acte -> PDF -> QR -> page publique)
- Base de dev propre (V21 seed v1 jouable)

## Démarrage

    cp .env.example .env
    docker compose up -d
    open http://localhost:4200

Comptes de test : citoyen, agent, admin (mot de passe Test1234!)

## Bloqué

Signature électronique PKI Burkina (attente certificat).

## A trancher avec le métier

Phase 4b, qui peut révoquer un acte, autorité de certification.

## Documentation complète

Voir REPRISE_PROJET.md (journal complet session 1 -> 27).
