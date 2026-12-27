-- Runtime : Dossier → ChampValeur, HistoriqueEtat

CREATE TABLE dossiers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reference VARCHAR(100) NOT NULL UNIQUE,
    procedure_version_id UUID NOT NULL REFERENCES procedure_versions(id),
    usager_id VARCHAR(100) NOT NULL, -- clé externe vers service usager (Keycloak sub, etc.)
    usager_nom VARCHAR(255),
    usager_email VARCHAR(255),
    usager_telephone VARCHAR(50),
    statut VARCHAR(30) NOT NULL DEFAULT 'BROUILLON', -- BROUILLON, EN_COURS, EN_INSTRUCTION, VALIDE, REJETE, CLOTURE, ANNULE
    operation_courante_id UUID REFERENCES operations(id),
    date_depot TIMESTAMP,
    date_derniere_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_cloture TIMESTAMP,
    motif_rejet TEXT,
    agent_instructeur_id VARCHAR(100),
    agent_instructeur_nom VARCHAR(255),
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cree_par VARCHAR(100),
    modifie_par VARCHAR(100)
);

CREATE INDEX idx_dossiers_reference ON dossiers(reference);
CREATE INDEX idx_dossiers_procedure_version_id ON dossiers(procedure_version_id);
CREATE INDEX idx_dossiers_usager_id ON dossiers(usager_id);
CREATE INDEX idx_dossiers_statut ON dossiers(statut);
CREATE INDEX idx_dossiers_operation_courante_id ON dossiers(operation_courante_id);
CREATE INDEX idx_dossiers_date_depot ON dossiers(date_depot);
CREATE INDEX idx_dossiers_agent_instructeur_id ON dossiers(agent_instructeur_id);

CREATE TABLE champ_valeurs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    dossier_id UUID NOT NULL REFERENCES dossiers(id) ON DELETE CASCADE,
    champ_id UUID NOT NULL REFERENCES champs(id) ON DELETE CASCADE,
    operation_id UUID NOT NULL REFERENCES operations(id) ON DELETE CASCADE,
    valeur_text TEXT,
    valeur_nombre NUMERIC(20, 6),
    valeur_date DATE,
    valeur_boolean BOOLEAN,
    valeur_json JSONB, -- pour LISTE, FICHIER (métadonnées), MONTANT
    fichier_nom VARCHAR(255),
    fichier_type VARCHAR(100),
    fichier_taille BIGINT,
    fichier_donnees BYTEA,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modifie_par VARCHAR(100),
    UNIQUE (dossier_id, champ_id)
);

CREATE INDEX idx_champ_valeurs_dossier_id ON champ_valeurs(dossier_id);
CREATE INDEX idx_champ_valeurs_champ_id ON champ_valeurs(champ_id);
CREATE INDEX idx_champ_valeurs_operation_id ON champ_valeurs(operation_id);

CREATE TABLE historique_etats (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    dossier_id UUID NOT NULL REFERENCES dossiers(id) ON DELETE CASCADE,
    operation_id UUID REFERENCES operations(id),
    ancien_statut VARCHAR(30),
    nouveau_statut VARCHAR(30) NOT NULL,
    commentaire TEXT,
    metadonnees_json JSONB, -- ex: { "agent": "user123", "duree_ms": 1500, "api": "validation" }
    date_transition TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    auteur_id VARCHAR(100) NOT NULL,
    auteur_nom VARCHAR(255),
    auteur_type VARCHAR(20) NOT NULL DEFAULT 'USAGER', -- USAGER, AGENT, SYSTEM, EXTERNE
    ip_adresse VARCHAR(45),
    user_agent TEXT
);

CREATE INDEX idx_historique_etats_dossier_id ON historique_etats(dossier_id);
CREATE INDEX idx_historique_etats_date_transition ON historique_etats(date_transition);
CREATE INDEX idx_historique_etats_auteur_id ON historique_etats(auteur_id);
CREATE INDEX idx_historique_etats_auteur_type ON historique_etats(auteur_type);