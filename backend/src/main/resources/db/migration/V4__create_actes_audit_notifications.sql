-- Sorties et traçabilité : ActeDelivre, Audit, Notification

CREATE TABLE actes_delivres (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    dossier_id UUID NOT NULL REFERENCES dossiers(id) ON DELETE CASCADE,
    type_acte VARCHAR(50) NOT NULL, -- EXTRAIT_CASIER_JUDICIAIRE, ATTESTATION, CERTIFICAT, RECEPISSE, AUTRE
    reference VARCHAR(100) NOT NULL UNIQUE,
    libelle VARCHAR(255) NOT NULL,
    contenu_json JSONB, -- données structurées de l'acte
    fichier_nom VARCHAR(255),
    fichier_type VARCHAR(100),
    fichier_taille BIGINT,
    fichier_donnees BYTEA,
    date_delivrance TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_expiration TIMESTAMP,
    agent_delivreur_id VARCHAR(100),
    agent_delivreur_nom VARCHAR(255),
    statut VARCHAR(30) NOT NULL DEFAULT 'DELIVRE', -- DELIVRE, ANNULE, REVOQUE
    motif_annulation TEXT,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cree_par VARCHAR(100),
    modifie_par VARCHAR(100)
);

CREATE INDEX idx_actes_delivres_dossier_id ON actes_delivres(dossier_id);
CREATE INDEX idx_actes_delivres_reference ON actes_delivres(reference);
CREATE INDEX idx_actes_delivres_type_acte ON actes_delivres(type_acte);
CREATE INDEX idx_actes_delivres_date_delivrance ON actes_delivres(date_delivrance);
CREATE INDEX idx_actes_delivres_statut ON actes_delivres(statut);

CREATE TABLE audits (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    -- Contexte de l'action audité
    entite_type VARCHAR(50) NOT NULL, -- DOSSIER, PROCEDURE, OPERATION, CHAMP, ACTE, UTILISATEUR
    entite_id UUID NOT NULL,
    action VARCHAR(30) NOT NULL, -- CREATION, MODIFICATION, SUPPRESSION, CONSULTATION, TRANSITION_ETAT, DELIVRANCE
    -- Avant/Après pour MODIFICATION
    ancienne_valeur_json JSONB,
    nouvelle_valeur_json JSONB,
    -- Métadonnées
    auteur_id VARCHAR(100) NOT NULL,
    auteur_nom VARCHAR(255),
    auteur_type VARCHAR(20) NOT NULL DEFAULT 'USAGER', -- USAGER, AGENT, SYSTEM, EXTERNE
    ip_adresse VARCHAR(45),
    user_agent TEXT,
    -- Session/correlation
    session_id VARCHAR(100),
    correlation_id VARCHAR(100),
    -- Résultat
    succes BOOLEAN NOT NULL DEFAULT true,
    message_erreur TEXT,
    -- Horodatage immuable
    date_action TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Audit : INSERT ONLY, jamais UPDATE ni DELETE
CREATE INDEX idx_audits_entite ON audits(entite_type, entite_id);
CREATE INDEX idx_audits_auteur ON audits(auteur_id);
CREATE INDEX idx_audits_date ON audits(date_action);
CREATE INDEX idx_audits_action ON audits(action);
CREATE INDEX idx_audits_correlation ON audits(correlation_id);
CREATE INDEX idx_audits_session ON audits(session_id);

COMMENT ON TABLE audits IS 'Audit trail immutable : seules des INSERT sont autorisées. Pas de UPDATE ni DELETE.';

CREATE TABLE notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    destinataire_id VARCHAR(100) NOT NULL,
    destinataire_email VARCHAR(255),
    destinataire_telephone VARCHAR(50),
    type_notification VARCHAR(30) NOT NULL, -- EMAIL, SMS, PUSH, IN_APP
    canal VARCHAR(30) NOT NULL, -- EMAIL, SMS, WEBSOCKET, WEBHOOK
    sujet VARCHAR(255) NOT NULL,
    corps TEXT NOT NULL,
    metadonnees_json JSONB, -- { "dossier_id": "...", "acte_id": "...", "template": "..." }
    priorite INTEGER NOT NULL DEFAULT 0, -- -1 basse, 0 normale, 1 haute, 2 critique
    statut VARCHAR(30) NOT NULL DEFAULT 'EN_ATTENTE', -- EN_ATTENTE, ENVOYE, ECHEC, LU
    tentatives INTEGER NOT NULL DEFAULT 0,
    max_tentatives INTEGER NOT NULL DEFAULT 3,
    dernier_essai TIMESTAMP,
    date_envoi TIMESTAMP,
    erreur_message TEXT,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_modification TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cree_par VARCHAR(100)
);

CREATE INDEX idx_notifications_destinataire ON notifications(destinataire_id);
CREATE INDEX idx_notifications_statut ON notifications(statut);
CREATE INDEX idx_notifications_type_canal ON notifications(type_notification, canal);
CREATE INDEX idx_notifications_date_creation ON notifications(date_creation);
CREATE INDEX idx_notifications_priorite ON notifications(priorite DESC, date_creation);