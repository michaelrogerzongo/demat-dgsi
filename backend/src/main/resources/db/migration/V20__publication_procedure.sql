-- V20 : publication des procédures (cas complet 0.3 + 0.4).
--
-- 1. Statut de la procédure : BROUILLON (par défaut), PUBLIEE, ARCHIVEE.
--    Cohabite avec la colonne active (qui reste le mécanisme de retrait/remise en catalogue).
--
-- 2. Sur les versions : date_publication (Instant, null tant que non publiée)
--    et modele_document_final (nom du fichier modèle final, ex : modele_casier_v1.docx).
--
-- Backfill : une procédure qui a déjà une version EN_VIGUEUR devient PUBLIEE.
-- Les dates de publication des versions publiées avant V20 restent NULL (inconnues).

ALTER TABLE procedures
    ADD COLUMN statut VARCHAR(30) NOT NULL DEFAULT 'BROUILLON';

ALTER TABLE procedures
    ADD CONSTRAINT ck_procedures_statut
    CHECK (statut IN ('BROUILLON', 'PUBLIEE', 'ARCHIVEE'));

CREATE INDEX idx_procedures_statut ON procedures(statut);

ALTER TABLE procedure_versions
    ADD COLUMN date_publication TIMESTAMP,
    ADD COLUMN modele_document_final VARCHAR(255);

-- Backfill du statut des procédures : celles qui ont déjà une version EN_VIGUEUR sont publiées.
UPDATE procedures p
   SET statut = 'PUBLIEE'
 WHERE EXISTS (
     SELECT 1 FROM procedure_versions pv
      WHERE pv.procedure_id = p.id
        AND pv.statut = 'EN_VIGUEUR'
 );
