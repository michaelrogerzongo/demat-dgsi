-- V9 : organisations, profils, utilisateurs, affectations (CDC phase 0.1)
-- Keycloak fournit l'authentification (sub = utilisateurs.id).
-- Notre base gère les profils métier (SUPER_ADMIN, etc.) et les affectations.

CREATE TABLE organisations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nom VARCHAR(255) NOT NULL,
    parent_id UUID REFERENCES organisations(id) ON DELETE SET NULL,
    active BOOLEAN NOT NULL DEFAULT true,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_organisations_parent_id ON organisations(parent_id);

CREATE TABLE profils (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(50) NOT NULL UNIQUE,
    nom VARCHAR(255) NOT NULL,
    description TEXT,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE utilisateurs (
    id UUID PRIMARY KEY,
    nom VARCHAR(255) NOT NULL,
    email VARCHAR(255),
    telephone VARCHAR(50),
    type_utilisateur VARCHAR(20) NOT NULL,
    numero_cnib VARCHAR(50),
    date_naissance DATE,
    actif BOOLEAN NOT NULL DEFAULT true,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_utilisateurs_type CHECK (type_utilisateur IN ('AGENT', 'CITOYEN'))
);

CREATE INDEX idx_utilisateurs_type ON utilisateurs(type_utilisateur);
CREATE INDEX idx_utilisateurs_email ON utilisateurs(email);

CREATE TABLE affectations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    utilisateur_id UUID NOT NULL REFERENCES utilisateurs(id) ON DELETE CASCADE,
    organisation_id UUID NOT NULL REFERENCES organisations(id) ON DELETE CASCADE,
    profil_id UUID NOT NULL REFERENCES profils(id),
    active BOOLEAN NOT NULL DEFAULT true,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_affectations_unique UNIQUE (utilisateur_id, organisation_id, profil_id)
);

CREATE INDEX idx_affectations_utilisateur ON affectations(utilisateur_id);
CREATE INDEX idx_affectations_organisation ON affectations(organisation_id);
CREATE INDEX idx_affectations_profil ON affectations(profil_id);

INSERT INTO profils (id, code, nom, description) VALUES
  ('00000000-0000-0000-0000-000000000001', 'SUPER_ADMIN', 'Super administrateur', 'Tous les droits, sur toutes les organisations'),
  ('00000000-0000-0000-0000-000000000002', 'ADMIN_ORGANISATION', 'Administrateur d organisation', 'Gère une organisation et ses agents'),
  ('00000000-0000-0000-0000-000000000003', 'RESPONSABLE_PROCEDURE', 'Responsable de procedure', 'Crée et publie des procédures'),
  ('00000000-0000-0000-0000-000000000004', 'INTERVENANT', 'Intervenant', 'Traite les dossiers qui lui sont assignés')
ON CONFLICT (code) DO NOTHING;
