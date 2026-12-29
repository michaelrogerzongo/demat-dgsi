-- Le citoyen lit ses notifications dans l'application : on retient quand.
-- Vide = pas encore lue.
ALTER TABLE notifications ADD COLUMN lue_le TIMESTAMP;

CREATE INDEX idx_notifications_non_lues ON notifications (destinataire_id) WHERE lue_le IS NULL;
