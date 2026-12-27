-- V22 : les profils métier deviennent obligatoires pour traiter un dossier ou délivrer un acte.
-- Les personnes déjà désignées reçoivent le profil correspondant dans l'organisation de la
-- procédure, pour ne pas perdre leurs droits. Une affectation révoquée reste révoquée.

INSERT INTO affectations (utilisateur_id, organisation_id, profil_id)
SELECT DISTINCT oi.utilisateur_id, p.organisation_id, pr.id
FROM operation_intervenants oi
JOIN operations o ON o.id = oi.operation_id
JOIN procedure_versions pv ON pv.id = o.procedure_version_id
JOIN procedures p ON p.id = pv.procedure_id
JOIN profils pr ON pr.code = 'INTERVENANT'
WHERE p.organisation_id IS NOT NULL
ON CONFLICT (utilisateur_id, organisation_id, profil_id) DO NOTHING;

INSERT INTO affectations (utilisateur_id, organisation_id, profil_id)
SELECT DISTINCT p.responsable_id, p.organisation_id, pr.id
FROM procedures p
JOIN profils pr ON pr.code = 'RESPONSABLE_PROCEDURE'
WHERE p.organisation_id IS NOT NULL AND p.responsable_id IS NOT NULL
ON CONFLICT (utilisateur_id, organisation_id, profil_id) DO NOTHING;
