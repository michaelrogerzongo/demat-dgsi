-- Les premières notifications ont été écrites sans accents et le citoyen les lit maintenant dans l'application.
-- Seules les formules de l'application sont corrigées : le message d'un agent (après « Message : »
-- ou « Motif : ») et le nom de l'acte restent tels quels.
UPDATE notifications
SET sujet = regexp_replace(regexp_replace(sujet,
        '^Mise a jour de votre dossier', 'Mise à jour de votre dossier'),
        '^Votre document est pret :', 'Votre document est prêt :')
WHERE sujet LIKE 'Mise a jour de votre dossier%' OR sujet LIKE 'Votre document est pret :%';

UPDATE notifications
SET corps = regexp_replace(regexp_replace(regexp_replace(regexp_replace(regexp_replace(regexp_replace(corps,
        '^(Votre demande \S*) a ete recue\.', '\1 a été reçue.'),
        '^(Votre demande \S*) a ete acceptee\.', '\1 a été acceptée.'),
        '^(Votre demande \S*) a ete refusee\.', '\1 a été refusée.'),
        '^(Votre demande \S*) a ete retiree\.', '\1 a été retirée.'),
        '^Votre complement (pour le dossier \S*) a bien ete recu\.', 'Votre complément \1 a bien été reçu.'),
        '^(Votre dossier \S*) est en attente de complement\.', '\1 est en attente de complément.')
WHERE type_notification = 'STATUT_DOSSIER';

UPDATE notifications
SET corps = regexp_replace(corps,
        ' est pret \(reference (\S+)\)\. Connectez-vous et ouvrez le dossier (\S+) pour le telecharger\.$',
        ' est prêt (référence \1). Connectez-vous et ouvrez le dossier \2 pour le télécharger.')
WHERE type_notification = 'ACTE_DELIVRE';

UPDATE notifications
SET corps = regexp_replace(regexp_replace(corps,
        '^(Le dossier \S+ est en retard sur l)''operation ', '\1''opération '),
        'Echeance depassee depuis le (\S+)\.$', 'Échéance dépassée depuis le \1.')
WHERE type_notification = 'ESCALADE_OPERATION';
