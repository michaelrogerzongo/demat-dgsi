package bf.gov.dgsi.demat.wopi;

import java.util.Locale;

/** Mode d'ouverture d'un modèle dans l'éditeur. */
public enum ModeAcces {
    EDITION, LECTURE;

    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** « edition » (par défaut) ou « lecture ». */
    public static ModeAcces depuis(String valeur) {
        if (valeur == null || valeur.isBlank()) return EDITION;
        for (ModeAcces m : values()) {
            if (m.name().equalsIgnoreCase(valeur.trim())) return m;
        }
        throw new IllegalArgumentException("Mode d'ouverture inconnu : « " + valeur + " ». Valeurs possibles : edition, lecture.");
    }
}
