-- V13 : observations (notes de travail des agents sur un dossier).
-- Une observation est immuable : pas de mise à jour, pas de suppression.
-- Distincte de l'audit (qui trace les transitions) et des commentaires
-- de décision (qui sont attachés à une ligne d'historique_operations).

CREATE TABLE observations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    dossier_id UUID NOT NULL REFERENCES dossiers(id) ON DELETE CASCADE,
    auteur_id VARCHAR(100) NOT NULL,
    auteur_nom VARCHAR(255),
    auteur_type VARCHAR(20) NOT NULL DEFAULT 'AGENT',
    contenu TEXT NOT NULL,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_observations_dossier_id ON observations(dossier_id);
CREATE INDEX idx_observations_date_creation ON observations(date_creation);
