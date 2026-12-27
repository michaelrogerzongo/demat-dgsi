-- V23 : alignement sur le rapport Deliacte.
-- 1. Noms des profils : ceux du rapport. Les codes ne changent pas.
UPDATE profils SET nom = 'Administrateur d''organisation',
    description = 'Crée les procédures de son organisation et nomme les managers' WHERE code = 'ADMIN_ORGANISATION';
UPDATE profils SET nom = 'Manager de procédure',
    description = 'Configure les opérations, affecte les agents et publie ses procédures' WHERE code = 'RESPONSABLE_PROCEDURE';
UPDATE profils SET nom = 'Agent',
    description = 'Traite les dossiers des opérations qui lui sont confiées' WHERE code = 'INTERVENANT';

-- 2. Toute procédure a au moins une version : la version 0, en brouillon.
--    Les numéros déjà attribués ne changent pas.
INSERT INTO procedure_versions (procedure_id, version_numero, libelle, date_debut_validite, statut, cree_par)
SELECT p.id, 0, 'Version 0', CURRENT_DATE, 'BROUILLON', 'migration-v23'
FROM procedures p
WHERE NOT EXISTS (SELECT 1 FROM procedure_versions pv WHERE pv.procedure_id = p.id);
