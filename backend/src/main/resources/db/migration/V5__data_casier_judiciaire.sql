-- Donnees de reference : procedure Casier judiciaire (phases 0 a 5)
-- 1 procedure, 1 version, 6 operations, 38 champs

INSERT INTO procedures (code, libelle, description, active, date_creation, cree_par)
VALUES (
    'CASIER_JUD',
    'Demande d''extrait de casier judiciaire',
    'Procédure de demande et délivrance d''extrait de casier judiciaire (bulletins n°1, n°2, n°3) pour les personnes physiques et morales.',
    true, NOW(), 'system'
)
ON CONFLICT (code) DO NOTHING;

INSERT INTO procedure_versions (procedure_id, version_numero, libelle, description, date_debut_validite, active, date_creation, cree_par)
SELECT id, 1, 'Version 1 - Procédure standard',
    'Version initiale avec 6 phases : dépôt, vérification, instruction, validation, délivrance, clôture.',
    CURRENT_DATE, true, NOW(), 'system'
FROM procedures WHERE code = 'CASIER_JUD'
ON CONFLICT (procedure_id, version_numero) DO NOTHING;

INSERT INTO operations (procedure_version_id, code, libelle, description, ordre, type_operation, est_obligatoire, active, date_creation, cree_par)
SELECT pv.id, v.code, v.libelle, v.description, v.ordre, v.type_operation, true, true, NOW(), 'system'
FROM (VALUES
    ('DEPOT', 'Dépôt de la demande', 'Le demandeur soumet sa demande d''extrait de casier judiciaire avec les pièces justificatives.', 0, 'SAISIE'),
    ('VERIFICATION_PIECES', 'Vérification des pièces', 'L''agent vérifie la complétude et la validité des pièces fournies.', 1, 'VALIDATION'),
    ('INSTRUCTION', 'Instruction du dossier', 'Consultation du casier judiciaire national, vérification des mentions, décision de délivrance ou refus.', 2, 'INSTRUCTION'),
    ('VALIDATION', 'Validation de la décision', 'Le supérieur hiérarchique valide la décision d''octroi ou de refus.', 3, 'VALIDATION'),
    ('DELIVRANCE', 'Délivrance de l''acte', 'Génération et remise de l''extrait de casier judiciaire au demandeur.', 4, 'DELIVRANCE'),
    ('CLOTURE', 'Clôture du dossier', 'Archivage du dossier, notification de fin de procédure.', 5, 'CLOTURE')
) AS v(code, libelle, description, ordre, type_operation)
JOIN procedures p ON p.code = 'CASIER_JUD'
JOIN procedure_versions pv ON pv.procedure_id = p.id AND pv.version_numero = 1
ON CONFLICT (procedure_version_id, code) DO NOTHING;

INSERT INTO champs (operation_id, code, libelle, description, type_champ, options_json, validation_regex, validation_message, ordre, est_obligatoire, est_visible, est_en_ligne, valeur_defaut, aide_contextuelle, active, date_creation, cree_par)
SELECT o.id, v.code, v.libelle, v.description, v.type_champ, CAST(v.options_json AS jsonb), v.regex, v.message, v.ordre, v.obligatoire, true, v.en_ligne, v.defaut, v.aide, true, NOW(), 'system'
FROM (VALUES
    -- DEPOT (14 champs)
    ('DEPOT', 'TYPE_DEMANDEUR', 'Type de demandeur', 'Personne physique ou morale', 'LISTE', '["PHYSIQUE","MORALE"]', NULL, NULL, 0, true, true, 'PHYSIQUE', 'Sélectionnez le type de demandeur'),
    ('DEPOT', 'CIVILITE', 'Civilité', 'Monsieur, Madame, etc.', 'LISTE', '["M","MME","MLLE"]', NULL, NULL, 1, false, true, 'M', 'Civilité du demandeur'),
    ('DEPOT', 'NOM', 'Nom de famille', 'Nom de naissance ou nom d''usage', 'TEXTE', NULL, '^[A-ZÀÂÄÉÈÊËÏÎÔÖÙÛÜŸÇa-zàâäéèêëïîôöùûüÿç\-\s]{1,100}$', 'Nom invalide (lettres, tirets, espaces uniquement)', 2, true, true, NULL, 'Nom de famille du demandeur'),
    ('DEPOT', 'PRENOMS', 'Prénoms', 'Tous les prénoms usuels', 'TEXTE', NULL, '^[A-ZÀÂÄÉÈÊËÏÎÔÖÙÛÜŸÇa-zàâäéèêëïîôöùûüÿç\-\s]{1,150}$', 'Prénoms invalides', 3, true, true, NULL, 'Prénoms du demandeur'),
    ('DEPOT', 'DATE_NAISSANCE', 'Date de naissance', 'JJ/MM/AAAA', 'DATE', NULL, NULL, NULL, 4, true, true, NULL, 'Date de naissance du demandeur'),
    ('DEPOT', 'LIEU_NAISSANCE', 'Lieu de naissance', 'Commune et pays de naissance', 'TEXTE', NULL, NULL, NULL, 5, true, true, NULL, 'Ville et pays de naissance'),
    ('DEPOT', 'NATIONALITE', 'Nationalité', 'Nationalité du demandeur', 'LISTE', '["BURKINABE","FRANCAISE","AUTRE"]', NULL, NULL, 6, true, true, 'BURKINABE', 'Nationalité du demandeur'),
    ('DEPOT', 'NUM_PIECE_IDENTITE', 'Numéro pièce d''identité', 'CNI, passeport ou titre de séjour', 'TEXTE', NULL, '^[A-Z0-9]{6,20}$', 'Numéro de pièce invalide', 7, true, true, NULL, 'Numéro de la carte d''identité ou du passeport'),
    ('DEPOT', 'TYPE_BULLETIN', 'Type de bulletin demandé', 'Bulletin n°1, n°2 ou n°3', 'LISTE', '["B1","B2","B3"]', NULL, NULL, 8, true, true, 'B3', 'B3 pour usage personnel, B2 pour administration, B1 pour judiciaire'),
    ('DEPOT', 'EMAIL', 'Adresse email', 'Pour notification de disponibilité', 'EMAIL', NULL, '^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$', 'Format email invalide', 9, true, true, NULL, 'Email pour recevoir la notification'),
    ('DEPOT', 'TELEPHONE', 'Numéro de téléphone', 'Format international +226 XX XX XX XX', 'TELEPHONE', NULL, '^\+?[0-9\s\-]{8,20}$', 'Format téléphone invalide', 10, false, true, NULL, 'Téléphone pour contact'),
    ('DEPOT', 'ADRESSE_POSTALE', 'Adresse postale', 'Adresse complète pour envoi postal', 'TEXTE', NULL, NULL, NULL, 11, false, true, NULL, 'Adresse pour envoi de l''acte par courrier'),
    ('DEPOT', 'PIECE_IDENTITE', 'Pièce d''identité (scan)', 'Recto/verso CNI ou passeport', 'FICHIER', '{"types_acceptes":["image/jpeg","image/png","application/pdf"],"taille_max_mo":5}', NULL, NULL, 12, true, true, NULL, 'Scan lisible de la pièce d''identité'),
    ('DEPOT', 'MANDAT', 'Mandat (si tiers)', 'Procuration si demande par un tiers', 'FICHIER', '{"types_acceptes":["image/jpeg","image/png","application/pdf"],"taille_max_mo":5}', NULL, NULL, 13, false, true, NULL, 'Procuration signée si demande par un tiers'),

    -- VERIFICATION_PIECES (5 champs)
    ('VERIFICATION_PIECES', 'PIECES_COMPLETES', 'Pièces complètes ?', 'Toutes les pièces requises sont fournies', 'BOOLEAN', NULL, NULL, NULL, 0, true, false, 'false', 'Cochez si le dossier est complet'),
    ('VERIFICATION_PIECES', 'PIECES_MANQUANTES', 'Pièces manquantes', 'Liste des pièces à demander au demandeur', 'TEXTE', NULL, NULL, NULL, 1, false, false, NULL, 'Détaillez les pièces manquantes'),
    ('VERIFICATION_PIECES', 'DATE_VERIFICATION', 'Date de vérification', 'Date à laquelle l''agent a vérifié', 'DATE', NULL, NULL, NULL, 2, true, false, NULL, 'Date de la vérification'),
    ('VERIFICATION_PIECES', 'AGENT_VERIFICATEUR', 'Agent vérificateur', 'Identifiant de l''agent', 'TEXTE', NULL, NULL, NULL, 3, true, false, NULL, 'Votre identifiant agent'),
    ('VERIFICATION_PIECES', 'COMMENTAIRE_VERIFICATION', 'Commentaire', 'Observations sur les pièces', 'TEXTE', NULL, NULL, NULL, 4, false, false, NULL, 'Commentaire libre'),

    -- INSTRUCTION (6 champs)
    ('INSTRUCTION', 'RESULTAT_CONSULTATION', 'Résultat consultation casier', 'Mentions trouvées ou casier vierge', 'LISTE', '["VIERGE","AVEC_MENTIONS","ERREUR_CONSULTATION"]', NULL, NULL, 0, true, false, NULL, 'Résultat de la consultation du casier national'),
    ('INSTRUCTION', 'MENTIONS_DETAILLEES', 'Mentions détaillées', 'Détail des condamnations si applicable', 'TEXTE', NULL, NULL, NULL, 1, false, false, NULL, 'Liste des mentions (nature, date, juridiction)'),
    ('INSTRUCTION', 'DECISION_INSTRUCTION', 'Décision', 'Accorder ou refuser la délivrance', 'LISTE', '["ACCORDER","REFUSER","AJOURNER"]', NULL, NULL, 2, true, false, NULL, 'Décision de l''instructeur'),
    ('INSTRUCTION', 'MOTIF_REFUS', 'Motif de refus', 'Si décision = REFUSER', 'TEXTE', NULL, NULL, NULL, 3, false, false, NULL, 'Motif juridique du refus'),
    ('INSTRUCTION', 'DATE_INSTRUCTION', 'Date d''instruction', 'Date de traitement', 'DATE', NULL, NULL, NULL, 4, true, false, NULL, 'Date de l''instruction'),
    ('INSTRUCTION', 'INSTRUCTEUR', 'Instructeur', 'Identifiant de l''instructeur', 'TEXTE', NULL, NULL, NULL, 5, true, false, NULL, 'Votre identifiant'),

    -- VALIDATION (4 champs)
    ('VALIDATION', 'VALIDATION_SUPERIEUR', 'Validation du supérieur', 'Approuver ou rejeter la décision', 'LISTE', '["APPROUVEE","REJETEE","RETOUR_INSTRUCTION"]', NULL, NULL, 0, true, false, NULL, 'Décision du supérieur hiérarchique'),
    ('VALIDATION', 'COMMENTAIRE_VALIDATION', 'Commentaire validation', 'Observations du supérieur', 'TEXTE', NULL, NULL, NULL, 1, false, false, NULL, 'Commentaire du supérieur'),
    ('VALIDATION', 'DATE_VALIDATION', 'Date de validation', 'Date de la décision hiérarchique', 'DATE', NULL, NULL, NULL, 2, true, false, NULL, 'Date de validation'),
    ('VALIDATION', 'VALIDATEUR', 'Validateur', 'Identifiant du supérieur', 'TEXTE', NULL, NULL, NULL, 3, true, false, NULL, 'Votre identifiant'),

    -- DELIVRANCE (5 champs)
    ('DELIVRANCE', 'MODE_DELIVRANCE', 'Mode de délivrance', 'Remise en main propre, courrier, numérique', 'LISTE', '["MAIN_PROPRE","COURRIER","NUMERIQUE"]', NULL, NULL, 0, true, false, 'MAIN_PROPRE', 'Mode de remise de l''acte'),
    ('DELIVRANCE', 'NUMERO_ACTE', 'Numéro d''acte', 'Numéro unique de l''extrait délivré', 'TEXTE', NULL, '^CJ-[0-9]{4}-[0-9]{6}$', 'Format : CJ-YYYY-NNNNNN', 1, true, false, NULL, 'Numéro unique de l''extrait'),
    ('DELIVRANCE', 'DATE_DELIVRANCE', 'Date de délivrance', 'Date de remise effective', 'DATE', NULL, NULL, NULL, 2, true, false, NULL, 'Date de délivrance'),
    ('DELIVRANCE', 'AGENT_DELIVREUR', 'Agent délivreur', 'Identifiant de l''agent qui remet l''acte', 'TEXTE', NULL, NULL, NULL, 3, true, false, NULL, 'Votre identifiant'),
    ('DELIVRANCE', 'SIGNATURE_DEMANDEUR', 'Signature demandeur', 'Accusé de réception (numérique ou scan)', 'FICHIER', '{"types_acceptes":["image/jpeg","image/png","application/pdf"],"taille_max_mo":2}', NULL, NULL, 4, false, false, NULL, 'Signature ou accusé de réception'),

    -- CLOTURE (4 champs)
    ('CLOTURE', 'DATE_CLOTURE', 'Date de clôture', 'Date de fin de procédure', 'DATE', NULL, NULL, NULL, 0, true, false, NULL, 'Date de clôture du dossier'),
    ('CLOTURE', 'AGENT_CLOTURE', 'Agent clôturant', 'Identifiant de l''agent clôturant', 'TEXTE', NULL, NULL, NULL, 1, true, false, NULL, 'Votre identifiant'),
    ('CLOTURE', 'ARCHIVE_REFERENCE', 'Référence archivage', 'Cote d''archivage du dossier', 'TEXTE', NULL, NULL, NULL, 2, false, false, NULL, 'Référence dans le système d''archivage'),
    ('CLOTURE', 'NOTIFICATION_ENVOYEE', 'Notification finale envoyée ?', 'Confirmation envoi notification clôture', 'BOOLEAN', NULL, NULL, NULL, 3, true, false, 'false', 'Notification envoyée au demandeur')
) AS v(op_code, code, libelle, description, type_champ, options_json, regex, message, ordre, obligatoire, en_ligne, defaut, aide)
JOIN procedures p ON p.code = 'CASIER_JUD'
JOIN procedure_versions pv ON pv.procedure_id = p.id AND pv.version_numero = 1
JOIN operations o ON o.procedure_version_id = pv.id AND o.code = v.op_code
ON CONFLICT (operation_id, code) DO NOTHING;
