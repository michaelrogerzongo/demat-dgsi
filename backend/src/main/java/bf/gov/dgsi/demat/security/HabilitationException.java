package bf.gov.dgsi.demat.security;

import org.springframework.security.access.AccessDeniedException;

/** Refus lié aux profils métier. Son message est destiné à l'utilisateur (réponse 403). */
public class HabilitationException extends AccessDeniedException {
    public HabilitationException(String message) {
        super(message);
    }
}
