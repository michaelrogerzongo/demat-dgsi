-- Catalogue des procédures : Procedure → ProcedureVersion → Operation → Champ

CREATE TABLE procedures (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(50) NOT NULL UNIQUE,
    libelle VARCHAR(255) NOT NULL,
    description TEXT,
    active BOOLEAN NOT NULL DEFAULT true,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cree_par VARCHAR(100),
    modifie_par VARCHAR(100)
);

CREATE INDEX idx_procedures_code ON procedures(code);
CREATE INDEX idx_procedures_active ON procedures(active);

CREATE TABLE procedure_versions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    procedure_id UUID NOT NULL REFERENCES procedures(id) ON DELETE CASCADE,
    version_numero INTEGER NOT NULL,
    libelle VARCHAR(255) NOT NULL,
    description TEXT,
    date_debut_validite DATE NOT NULL,
    date_fin_validite DATE,
    active BOOLEAN NOT NULL DEFAULT true,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cree_par VARCHAR(100),
    modifie_par VARCHAR(100),
    UNIQUE (procedure_id, version_numero)
);

CREATE INDEX idx_procedure_versions_procedure_id ON procedure_versions(procedure_id);
CREATE INDEX idx_procedure_versions_active ON procedure_versions(active);
CREATE INDEX idx_procedure_versions_dates ON procedure_versions(date_debut_validite, date_fin_validite);

CREATE TABLE operations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    procedure_version_id UUID NOT NULL REFERENCES procedure_versions(id) ON DELETE CASCADE,
    code VARCHAR(50) NOT NULL,
    libelle VARCHAR(255) NOT NULL,
    description TEXT,
    ordre INTEGER NOT NULL DEFAULT 0,
    type_operation VARCHAR(30) NOT NULL DEFAULT 'SAISIE', -- SAISIE, VALIDATION, DECISION, NOTIFICATION, EXTERNE
    est_obligatoire BOOLEAN NOT NULL DEFAULT true,
    active BOOLEAN NOT NULL DEFAULT true,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cree_par VARCHAR(100),
    modifie_par VARCHAR(100),
    UNIQUE (procedure_version_id, code)
);

CREATE INDEX idx_operations_procedure_version_id ON operations(procedure_version_id);
CREATE INDEX idx_operations_ordre ON operations(procedure_version_id, ordre);
CREATE INDEX idx_operations_type ON operations(type_operation);

CREATE TABLE champs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    operation_id UUID NOT NULL REFERENCES operations(id) ON DELETE CASCADE,
    code VARCHAR(50) NOT NULL,
    libelle VARCHAR(255) NOT NULL,
    description TEXT,
    type_champ VARCHAR(30) NOT NULL, -- TEXTE, NOMBRE, DATE, BOOLEAN, LISTE, FICHIER, MONTANT, EMAIL, TELEPHONE
    options_json JSONB, -- pour LISTE: ["opt1","opt2"], pour MONTANT: {"devise":"XOF","decimales":0}
    validation_regex VARCHAR(500),
    validation_message VARCHAR(255),
    ordre INTEGER NOT NULL DEFAULT 0,
    est_obligatoire BOOLEAN NOT NULL DEFAULT false,
    est_visible BOOLEAN NOT NULL DEFAULT true,
    est_en_ligne BOOLEAN NOT NULL DEFAULT true, -- affiché dans le formulaire en ligne
    valeur_defaut TEXT,
    aide_contextuelle TEXT,
    active BOOLEAN NOT NULL DEFAULT true,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cree_par VARCHAR(100),
    modifie_par VARCHAR(100),
    UNIQUE (operation_id, code)
);

CREATE INDEX idx_champs_operation_id ON champs(operation_id);
CREATE INDEX idx_champs_ordre ON champs(operation_id, ordre);
CREATE INDEX idx_champs_type ON champs(type_champ);