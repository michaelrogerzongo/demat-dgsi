-- Alignement du modèle ProcedureVersion sur le diagramme de classe du CDC.
-- Remplace active:Boolean par statut:StatutVersion (BROUILLON, EN_VIGUEUR, REMPLACEE).

-- 1. Nouvelle colonne statut (BROUILLON par défaut)
ALTER TABLE procedure_versions ADD COLUMN statut VARCHAR(20) NOT NULL DEFAULT 'BROUILLON';

-- 2. Conversion des données : tout ce qui était actif devient EN_VIGUEUR
UPDATE procedure_versions SET statut = 'EN_VIGUEUR' WHERE active = true;
-- (les autres restent BROUILLON — état initial de toute nouvelle version)

-- 3. Contrainte CHECK (3 valeurs autorisées)
ALTER TABLE procedure_versions ADD CONSTRAINT ck_procedure_versions_statut
  CHECK (statut IN ('BROUILLON','EN_VIGUEUR','REMPLACEE'));

-- 4. Index (remplace celui sur `active`)
DROP INDEX IF EXISTS idx_procedure_versions_active;
CREATE INDEX idx_procedure_versions_statut ON procedure_versions(statut);

-- 5. Suppression de l'ancienne colonne
ALTER TABLE procedure_versions DROP COLUMN active;
