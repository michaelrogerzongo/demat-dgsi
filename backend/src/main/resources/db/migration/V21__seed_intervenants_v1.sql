-- Seed des intervenants sur la version 1 de CASIER_JUD.
-- Le seed V5 ne creait pas d'intervenants (les tables n'existaient pas encore : V17).
-- Sans intervenant, une operation hors DEPOT est injouable (aucun agent ne peut prendre en charge).
--
-- L'utilisateur Awa Traore doit avoir l'UUID Keycloak de l'agent (sub du JWT) pour que
-- le circuit agent fonctionne. Si le realm Keycloak est reimporte, le sub change ->
-- re-synchroniser via POST /moi/synchroniser puis re-executer les INSERT intervenants.

INSERT INTO utilisateurs (id, nom, email, type_utilisateur, actif, date_creation, date_modification)
VALUES ('46c54646-adc1-415e-ad88-cdd262b36c36', 'Awa Traoré', 'agent@demat.local', 'AGENT', true, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

INSERT INTO operation_intervenants (operation_id, utilisateur_id)
SELECT o.id, '46c54646-adc1-415e-ad88-cdd262b36c36'
FROM operations o
JOIN procedure_versions pv ON pv.id = o.procedure_version_id
JOIN procedures p ON p.id = pv.procedure_id
WHERE p.code = 'CASIER_JUD'
  AND pv.version_numero = 1
  AND o.code IN ('VERIFICATION_PIECES', 'INSTRUCTION', 'VALIDATION', 'DELIVRANCE', 'CLOTURE')
ON CONFLICT (operation_id, utilisateur_id) DO NOTHING;
