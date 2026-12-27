-- Alignement des statuts sur le CDC (doc de reprise).
-- Avant : dossiers = BROUILLON, EN_COURS, EN_INSTRUCTION, VALIDE, REJETE, CLOTURE, ANNULE
--         actes    = DELIVRE, ANNULE, REVOQUE
-- Après : dossiers = BROUILLON, SOUMIS, EN_COURS, EN_ATTENTE_COMPLEMENT, ACCEPTE, REFUSE, ANNULE
--         actes    = VALIDE, REVOQUE, ANNULE

-- =====================================================================
-- 1. Conversion des dossiers existants (idempotent : UPDATE sans effet si vide)
-- =====================================================================

UPDATE dossiers SET statut = 'EN_COURS' WHERE statut = 'EN_INSTRUCTION';

-- CLOTURE : si motif_rejet renseigné -> REFUSE, sinon ACCEPTE
UPDATE dossiers SET statut = 'REFUSE'
 WHERE statut IN ('CLOTURE', 'VALIDE') AND motif_rejet IS NOT NULL;
UPDATE dossiers SET statut = 'ACCEPTE'
 WHERE statut IN ('CLOTURE', 'VALIDE') AND motif_rejet IS NULL;

UPDATE dossiers SET statut = 'REFUSE' WHERE statut = 'REJETE';

-- =====================================================================
-- 2. Contrainte CHECK sur dossiers.statut
-- =====================================================================

ALTER TABLE dossiers
  ADD CONSTRAINT ck_dossiers_statut
  CHECK (statut IN ('BROUILLON','SOUMIS','EN_COURS','EN_ATTENTE_COMPLEMENT','ACCEPTE','REFUSE','ANNULE'));

-- =====================================================================
-- 3. Conversion des actes existants
-- =====================================================================

UPDATE actes_delivres SET statut = 'VALIDE' WHERE statut = 'DELIVRE';

-- La colonne motif_annulation est renommée en motif_revocation (cohérence CDC)
ALTER TABLE actes_delivres RENAME COLUMN motif_annulation TO motif_revocation;

-- Défaut aligné sur l'enum Java
ALTER TABLE actes_delivres ALTER COLUMN statut SET DEFAULT 'VALIDE';

-- =====================================================================
-- 4. Contrainte CHECK sur actes_delivres.statut
-- =====================================================================

ALTER TABLE actes_delivres
  ADD CONSTRAINT ck_actes_delivres_statut
  CHECK (statut IN ('VALIDE','REVOQUE','ANNULE'));

-- =====================================================================
-- 5. Unicité : un seul acte VALIDE par dossier (CDC page 4)
-- =====================================================================
-- Nettoyage préalable : si plusieurs VALIDE existent pour un dossier,
-- on garde le plus récent, les autres passent à REVOQUE.

WITH doublons AS (
    SELECT id, ROW_NUMBER() OVER (PARTITION BY dossier_id ORDER BY date_delivrance DESC, id) AS rn
    FROM actes_delivres
    WHERE statut = 'VALIDE'
)
UPDATE actes_delivres a
   SET statut = 'REVOQUE',
       motif_revocation = COALESCE(a.motif_revocation, 'Doublon résolu par migration V6')
  FROM doublons d
 WHERE a.id = d.id AND d.rn > 1;

CREATE UNIQUE INDEX uk_actes_valide_par_dossier
    ON actes_delivres(dossier_id)
 WHERE statut = 'VALIDE';
