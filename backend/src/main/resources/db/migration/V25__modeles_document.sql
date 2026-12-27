-- V25 : modèles Word des documents délivrés. Chaque organisation a sa liste ;
-- l'administrateur ou le manager choisit celui de chaque procédure.
CREATE TABLE modeles_document (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organisation_id UUID NOT NULL REFERENCES organisations(id),
    nom VARCHAR(255) NOT NULL,
    fichier_nom VARCHAR(255) NOT NULL,
    fichier_donnees BYTEA NOT NULL,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cree_par VARCHAR(100),
    CONSTRAINT uk_modeles_document_nom UNIQUE (organisation_id, nom)
);

ALTER TABLE procedures ADD COLUMN modele_document_id UUID REFERENCES modeles_document(id);
-- Faux : un dossier accepté est terminé, sans document à délivrer.
ALTER TABLE procedures ADD COLUMN acte_delivre BOOLEAN NOT NULL DEFAULT TRUE;
