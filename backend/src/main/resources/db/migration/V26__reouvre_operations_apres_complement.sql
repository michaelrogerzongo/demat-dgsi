-- Un complément envoyé depuis l'espace du citoyen remettait le dossier EN_COURS sans rouvrir
-- l'opération : plus aucun agent ne pouvait le traiter. On la rouvre chez l'agent qui l'avait demandé.
INSERT INTO historique_operations (id, dossier_id, operation_id, numero_ordre, arrivee,
                                   pris_en_charge_par_id, pris_en_charge_par_nom, pris_en_charge_le,
                                   courante, date_creation, date_modification, cree_par)
SELECT gen_random_uuid(), h.dossier_id, h.operation_id, h.numero_ordre, now() AT TIME ZONE 'UTC',
       h.pris_en_charge_par_id, h.pris_en_charge_par_nom, now() AT TIME ZONE 'UTC',
       TRUE, now() AT TIME ZONE 'UTC', now() AT TIME ZONE 'UTC', 'migration-V26'
FROM (SELECT DISTINCT ON (dossier_id) * FROM historique_operations ORDER BY dossier_id, arrivee DESC) h
JOIN dossiers d ON d.id = h.dossier_id
WHERE d.statut = 'EN_COURS'
  AND h.decision = 'COMPLEMENT_DEMANDE'
  AND NOT EXISTS (SELECT 1 FROM historique_operations c WHERE c.dossier_id = d.id AND c.courante);
