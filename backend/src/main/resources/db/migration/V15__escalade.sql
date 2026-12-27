-- V15 : escalade des operations en retard (CDC page 2).
-- Le scheduler parcourt les historique_operations avec decision IS NULL
-- et echeance < now(). Chaque ligne est marquee pour ne pas renotifier.

ALTER TABLE historique_operations
    ADD COLUMN escalade_envoyee_le TIMESTAMP;

CREATE INDEX idx_historique_operations_escalade
    ON historique_operations(echeance)
 WHERE decision IS NULL AND escalade_envoyee_le IS NULL;
