package bf.gov.dgsi.demat.acte;

public enum StatutActe {
    VALIDE,
    REVOQUE,
    ANNULE;

    public static StatutActe depuis(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException("Le statut de l'acte est obligatoire.");
        }
        try {
            return StatutActe.valueOf(valeur.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                "Statut d'acte inconnu : '" + valeur + "'. Valeurs autorisées : VALIDE, REVOQUE, ANNULE.");
        }
    }
}
