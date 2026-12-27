-- V18 : suppression des colonnes champs.validation_regex et champs.validation_message.
-- Les données ont été migrées vers la table validations en V17 (une ligne par
-- champ qui portait une regex, type = REGEX). La table champs ne porte plus
-- ces deux colonnes.
ALTER TABLE champs DROP COLUMN validation_regex;
ALTER TABLE champs DROP COLUMN validation_message;
