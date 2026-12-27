-- V27 : édition des modèles dans le navigateur (Collabora Online).
-- Uniquement des ajouts, avec des valeurs par défaut : aucun modèle existant ne change.

-- Verrou d'édition : un modèle verrouillé s'ouvre en lecture seule pour tout le monde.
ALTER TABLE modeles_document ADD COLUMN edition_verrouillee BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE modeles_document ADD COLUMN verrouille_par VARCHAR(255);
ALTER TABLE modeles_document ADD COLUMN verrouille_le TIMESTAMP;

-- « Version N, modifiée le … par … », et détection des conflits entre deux enregistrements.
ALTER TABLE modeles_document ADD COLUMN numero_version INTEGER NOT NULL DEFAULT 1;
ALTER TABLE modeles_document ADD COLUMN date_modification TIMESTAMP;
ALTER TABLE modeles_document ADD COLUMN modifie_par VARCHAR(255);

UPDATE modeles_document SET date_modification = date_creation;
ALTER TABLE modeles_document ALTER COLUMN date_modification SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE modeles_document ALTER COLUMN date_modification SET NOT NULL;
