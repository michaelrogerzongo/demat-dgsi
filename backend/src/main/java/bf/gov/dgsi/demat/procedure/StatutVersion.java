package bf.gov.dgsi.demat.procedure;

/** Statut d'une version de procédure (aligné CDC). */
public enum StatutVersion {
    BROUILLON,   // en préparation, modifiable
    EN_VIGUEUR,  // publiée, active (une seule par procédure)
    REMPLACEE;   // archivée (figée, non modifiable)

    public static StatutVersion depuis(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException("Le statut de la version est obligatoire.");
        }
        try {
            return StatutVersion.valueOf(valeur.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Statut de version inconnu : '" + valeur + "'.");
        }
    }
}
