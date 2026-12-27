package bf.gov.dgsi.demat.service;

import java.util.List;

/**
 * Levée lorsque une ou plusieurs valeurs de champs ne respectent pas
 * les règles définies dans le catalogue (type, regex, options, obligatoire).
 */
public class ChampValidationException extends RuntimeException {

    private final List<String> erreurs;

    public ChampValidationException(List<String> erreurs) {
        super(String.join(" | ", erreurs));
        this.erreurs = List.copyOf(erreurs);
    }

    public List<String> getErreurs() {
        return erreurs;
    }
}
