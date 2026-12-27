package bf.gov.dgsi.demat.dossier;

public enum StatutDossier {
    BROUILLON,
    SOUMIS,
    EN_COURS,
    EN_ATTENTE_COMPLEMENT,
    ACCEPTE,
    REFUSE,
    ANNULE;

    public static StatutDossier depuis(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException("Le statut est obligatoire.");
        }
        try {
            return StatutDossier.valueOf(valeur.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                "Statut inconnu : '" + valeur + "'. Valeurs autorisées : " + valeursAutorisees());
        }
    }

    public static String valeursAutorisees() {
        StringBuilder sb = new StringBuilder();
        for (StatutDossier s : values()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(s.name());
        }
        return sb.toString();
    }
}
