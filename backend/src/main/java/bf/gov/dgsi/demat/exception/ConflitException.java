package bf.gov.dgsi.demat.exception;

/** Opération impossible car elle entre en conflit avec l'état existant (HTTP 409). */
public class ConflitException extends RuntimeException {
    public ConflitException(String message) {
        super(message);
    }
}
