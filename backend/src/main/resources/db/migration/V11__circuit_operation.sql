-- V11 : circuit par opération (CDC page 9).
-- - dossiers.revision : optimistic lock (@Version JPA)
-- - operations.delai_jours : délai de l'opération, pour l'échéance
-- - operations.regle_escalade_id : règle d'escalade appliquée (nullable)
-- - historique_operations : journal par opération (distinct de historique_etats)

ALTER TABLE dossiers
    ADD COLUMN revision BIGINT NOT NULL DEFAULT 1;

ALTER TABLE operations
    ADD COLUMN delai_jours INTEGER,
    ADD COLUMN regle_escalade_id UUID;

CREATE INDEX idx_operations_delai_jours ON operations(delai_jours);

CREATE TABLE historique_operations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    dossier_id UUID NOT NULL REFERENCES dossiers(id) ON DELETE CASCADE,
    operation_id UUID NOT NULL REFERENCES operations(id),
    numero_ordre INTEGER NOT NULL,
    arrivee TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    echeance TIMESTAMP,
    pris_en_charge_par_id VARCHAR(100),
    pris_en_charge_par_nom VARCHAR(255),
    pris_en_charge_le TIMESTAMP,
    decision VARCHAR(30),
    commentaire TEXT,
    date_decision TIMESTAMP,
    courante BOOLEAN NOT NULL DEFAULT true,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cree_par VARCHAR(100),
    modifie_par VARCHAR(100),
    CONSTRAINT ck_historique_operations_decision
        CHECK (decision IS NULL OR decision IN ('VALIDE', 'COMPLEMENT_DEMANDE', 'REFUSE'))
);

CREATE INDEX idx_historique_operations_dossier_id ON historique_operations(dossier_id);
CREATE INDEX idx_historique_operations_operation_id ON historique_operations(operation_id);
CREATE INDEX idx_historique_operations_courante ON historique_operations(dossier_id) WHERE courante = true;
CREATE INDEX idx_historique_operations_echeance ON historique_operations(echeance) WHERE decision IS NULL;

CREATE UNIQUE INDEX uk_historique_operations_courante
    ON historique_operations(dossier_id) WHERE courante = true;
