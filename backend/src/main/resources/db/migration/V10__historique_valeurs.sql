-- Historique des valeurs de champs (CDC page 9) :
-- "Il n'efface rien. La valeur corrigée devient une nouvelle ligne courante,
--  l'ancienne passe à courante = non."

-- 1. Ajouter la colonne courante (les lignes existantes deviennent courantes par défaut)
ALTER TABLE champ_valeurs ADD COLUMN courante BOOLEAN NOT NULL DEFAULT true;

-- 2. Supprimer l'ancienne contrainte UNIQUE (dossier_id, champ_id)
--    Nom réel en base : champ_valeurs_dossier_id_champ_id_key (auto-générée par Postgres via CREATE TABLE)
ALTER TABLE champ_valeurs DROP CONSTRAINT champ_valeurs_dossier_id_champ_id_key;

-- 3. Nouvelle contrainte partielle : une seule ligne courante=true par (dossier, champ)
CREATE UNIQUE INDEX uk_champ_valeurs_courante
    ON champ_valeurs(dossier_id, champ_id)
    WHERE courante = true;

-- 4. Index pour filtrage courant
CREATE INDEX idx_champ_valeurs_courante ON champ_valeurs(dossier_id, courante);
