-- V17 : Phase 3a — modèles pour intervenants par opération,
-- documents exigés par opération, validations typées, et responsable/organisation de procédure.
--
-- Ce lot est purement additif : les colonnes champs.validation_regex et
-- champs.validation_message sont conservées. Elles seront supprimées en V18
-- après bascule du code sur la table validations.
--
-- Migration des données : chaque champ qui porte une regex existante devient
-- une ligne validations (type = REGEX).

-- ---------------------------------------------------------------
-- 1. Procédures : organisation et responsable
-- ---------------------------------------------------------------
ALTER TABLE procedures
    ADD COLUMN organisation_id UUID REFERENCES organisations(id) ON DELETE SET NULL,
    ADD COLUMN responsable_id UUID REFERENCES utilisateurs(id) ON DELETE SET NULL;

CREATE INDEX idx_procedures_organisation_id ON procedures(organisation_id);
CREATE INDEX idx_procedures_responsable_id ON procedures(responsable_id);

-- ---------------------------------------------------------------
-- 2. Validations typées par champ
-- ---------------------------------------------------------------
CREATE TABLE validations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    champ_id UUID NOT NULL REFERENCES champs(id) ON DELETE CASCADE,
    type VARCHAR(30) NOT NULL,
    parametre VARCHAR(500),
    message VARCHAR(500),
    ordre INTEGER NOT NULL DEFAULT 1,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_validations_type CHECK (type IN (
        'REGEX', 'LONGUEUR_MIN', 'LONGUEUR_MAX',
        'DATE_MIN', 'DATE_MAX', 'VALEUR_MIN', 'VALEUR_MAX'
    ))
);

CREATE INDEX idx_validations_champ_id ON validations(champ_id);
CREATE INDEX idx_validations_champ_ordre ON validations(champ_id, ordre);

-- Migration : chaque champ avec regex → une validation REGEX.
INSERT INTO validations (id, champ_id, type, parametre, message, ordre)
SELECT gen_random_uuid(), c.id, 'REGEX', c.validation_regex, c.validation_message, 1
FROM champs c
WHERE c.validation_regex IS NOT NULL AND TRIM(c.validation_regex) <> '';

-- ---------------------------------------------------------------
-- 3. Intervenants par opération (M2M)
-- ---------------------------------------------------------------
CREATE TABLE operation_intervenants (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    operation_id UUID NOT NULL REFERENCES operations(id) ON DELETE CASCADE,
    utilisateur_id UUID NOT NULL REFERENCES utilisateurs(id) ON DELETE CASCADE,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_operation_intervenants UNIQUE (operation_id, utilisateur_id)
);

CREATE INDEX idx_operation_intervenants_operation_id ON operation_intervenants(operation_id);
CREATE INDEX idx_operation_intervenants_utilisateur_id ON operation_intervenants(utilisateur_id);

-- ---------------------------------------------------------------
-- 4. Documents exigés par opération (M2M)
-- ---------------------------------------------------------------
CREATE TABLE operation_documents_exiges (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    operation_id UUID NOT NULL REFERENCES operations(id) ON DELETE CASCADE,
    type_document_id UUID NOT NULL REFERENCES types_documents(id) ON DELETE RESTRICT,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_operation_documents_exiges UNIQUE (operation_id, type_document_id)
);

CREATE INDEX idx_operation_documents_exiges_operation_id ON operation_documents_exiges(operation_id);
CREATE INDEX idx_operation_documents_exiges_type_document_id ON operation_documents_exiges(type_document_id);
