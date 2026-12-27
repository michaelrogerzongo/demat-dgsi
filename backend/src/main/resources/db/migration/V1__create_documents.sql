CREATE TABLE documents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reference VARCHAR(100) NOT NULL UNIQUE,
    titre VARCHAR(255) NOT NULL,
    type_document VARCHAR(50) NOT NULL,
    contenu_text TEXT,
    fichier_nom VARCHAR(255),
    fichier_type VARCHAR(100),
    fichier_taille BIGINT,
    fichier_donnees BYTEA,
    statut VARCHAR(30) NOT NULL DEFAULT 'NOUVEAU',
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cree_par VARCHAR(100),
    modifie_par VARCHAR(100)
);

CREATE INDEX idx_documents_reference ON documents(reference);
CREATE INDEX idx_documents_statut ON documents(statut);
CREATE INDEX idx_documents_type ON documents(type_document);
CREATE INDEX idx_documents_date_creation ON documents(date_creation);