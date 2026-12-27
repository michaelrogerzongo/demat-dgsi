-- V19 : rattachement des documents à un dossier et à un type de document.
-- La colonne historique type_document (String) reste pour compatibilité,
-- mais devient nullable. Le nouveau lien se fait par type_document_id (FK types_documents).

ALTER TABLE documents
    ADD COLUMN dossier_id UUID REFERENCES dossiers(id) ON DELETE CASCADE,
    ADD COLUMN type_document_id UUID REFERENCES types_documents(id) ON DELETE RESTRICT;

ALTER TABLE documents ALTER COLUMN type_document DROP NOT NULL;

CREATE INDEX idx_documents_dossier_id ON documents(dossier_id);
CREATE INDEX idx_documents_type_document_id ON documents(type_document_id);

-- Backfill : rattache les éventuels documents existants dont type_document correspond à un types_documents.nom.
UPDATE documents d
   SET type_document_id = td.id
  FROM types_documents td
 WHERE d.type_document_id IS NULL
   AND d.type_document = td.nom;
