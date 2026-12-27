package bf.gov.dgsi.demat.wopi;

import java.util.Map;

/** Une réponse WOPI en erreur : code HTTP attendu par Collabora, et corps JSON éventuel. */
public class WopiException extends RuntimeException {

    private final int statut;
    private final transient Map<String, Object> corps;

    public WopiException(int statut, String message) {
        this(statut, message, Map.of());
    }

    public WopiException(int statut, String message, Map<String, Object> corps) {
        super(message);
        this.statut = statut;
        this.corps = corps;
    }

    public int statut() { return statut; }

    public Map<String, Object> corps() { return corps; }
}
