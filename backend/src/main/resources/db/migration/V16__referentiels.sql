-- V16 : référentiels communs (cas complet 0.2).
-- Trois tables : types_operations, types_documents, regles_escalade.
-- Les opérations existantes sont rattachées par FK ; aucune valeur n'est modifiée.
-- Seeds :
--   - 8 types d'opérations correspondant à l'énumération existante Operation.TypeOperation
--   - 2 types de documents du cas
--   - 1 règle d'escalade du cas

-- ---------------------------------------------------------------
-- 1. Types d'opérations
-- ---------------------------------------------------------------
CREATE TABLE types_operations (
    code VARCHAR(50) PRIMARY KEY,
    nom VARCHAR(255) NOT NULL,
    actif BOOLEAN NOT NULL DEFAULT true,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX uk_types_operations_nom ON types_operations(nom);

INSERT INTO types_operations (code, nom) VALUES
    ('SAISIE',       'Saisie'),
    ('VALIDATION',   'Validation'),
    ('INSTRUCTION',  'Instruction'),
    ('DECISION',     'Décision'),
    ('DELIVRANCE',   'Délivrance'),
    ('CLOTURE',      'Clôture'),
    ('NOTIFICATION', 'Notification'),
    ('EXTERNE',      'Étape externe')
ON CONFLICT (code) DO NOTHING;

-- ---------------------------------------------------------------
-- 2. Types de documents
-- ---------------------------------------------------------------
CREATE TABLE types_documents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nom VARCHAR(255) NOT NULL UNIQUE,
    formats_autorises VARCHAR(500) NOT NULL,
    taille_max_mo INTEGER NOT NULL CHECK (taille_max_mo > 0 AND taille_max_mo <= 100),
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO types_documents (nom, formats_autorises, taille_max_mo) VALUES
    ('Acte de naissance', 'pdf,jpg,png', 5),
    ('Acte délivré',      'pdf',          5)
ON CONFLICT (nom) DO NOTHING;

-- ---------------------------------------------------------------
-- 3. Règles d'escalade
-- ---------------------------------------------------------------
CREATE TABLE regles_escalade (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nom VARCHAR(255) NOT NULL UNIQUE,
    delai_declenchement_jours INTEGER NOT NULL
        CHECK (delai_declenchement_jours > 0 AND delai_declenchement_jours <= 365),
    action VARCHAR(50) NOT NULL
        CHECK (action IN ('ALERTE', 'ESCALADE', 'NOTIFICATION')),
    destinataire VARCHAR(50) NOT NULL
        CHECK (destinataire IN ('RESPONSABLE_PROCEDURE', 'ADMIN_ORGANISATION', 'SUPER_ADMIN')),
    active BOOLEAN NOT NULL DEFAULT true,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO regles_escalade (nom, delai_declenchement_jours, action, destinataire) VALUES
    ('Alerte au responsable après 1 jour de retard', 1, 'ALERTE', 'RESPONSABLE_PROCEDURE')
ON CONFLICT (nom) DO NOTHING;

-- ---------------------------------------------------------------
-- 4. Rattachement des opérations
-- ---------------------------------------------------------------
-- 4.1 La colonne type_operation passe de VARCHAR(30) à VARCHAR(50) pour
--     accepter les futurs codes du référentiel (longueur maximale 50).
ALTER TABLE operations ALTER COLUMN type_operation TYPE VARCHAR(50);

-- 4.2 FK type_operation -> types_operations.code
--     Les valeurs existantes (SAISIE, VALIDATION, ...) sont couvertes par le seed.
ALTER TABLE operations
    ADD CONSTRAINT fk_operations_type_operation
    FOREIGN KEY (type_operation) REFERENCES types_operations(code);

-- 4.3 FK regle_escalade_id -> regles_escalade.id (colonne déjà présente en V11)
ALTER TABLE operations
    ADD CONSTRAINT fk_operations_regle_escalade
    FOREIGN KEY (regle_escalade_id) REFERENCES regles_escalade(id);
