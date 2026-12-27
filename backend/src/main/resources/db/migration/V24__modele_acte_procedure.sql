-- V24 : le document délivré à la fin d'une procédure (titre et texte choisis par le manager).
-- Vides, l'acte prend le nom de la procédure et un texte standard.
ALTER TABLE procedures ADD COLUMN acte_titre VARCHAR(255);
ALTER TABLE procedures ADD COLUMN acte_texte TEXT;
