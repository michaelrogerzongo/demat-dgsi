-- V12 : code de suivi du dossier (CDC page 7).
-- Permet au citoyen de suivre et compléter son dossier sans authentification.
-- Format : 4 lettres/chiffres - 4 lettres/chiffres (ex: K7M2-9QXA).
-- Généré au passage BROUILLON -> SOUMIS.

ALTER TABLE dossiers
    ADD COLUMN code_suivi VARCHAR(20) UNIQUE;

CREATE INDEX idx_dossiers_code_suivi ON dossiers(code_suivi);
