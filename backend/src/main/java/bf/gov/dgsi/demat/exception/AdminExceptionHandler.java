package bf.gov.dgsi.demat.exception;

import bf.gov.dgsi.demat.exception.GlobalExceptionHandler.ErrorResponse;
import bf.gov.dgsi.demat.security.HabilitationException;
import bf.gov.dgsi.demat.service.ChampValidationException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Instant;

/**
 * Erreurs 404 / 409 / 403 / 400. Passe avant {@link GlobalExceptionHandler}, dont le
 * gestionnaire generique (Exception.class) transformerait sinon en 500 :
 *  - une route inconnue (NoResourceFoundException),
 *  - une violation de regle metier (IllegalStateException, ConflitException),
 *  - une ressource inconnue (RessourceIntrouvableException),
 *  - un refus d'acces (AccessDeniedException),
 *  - une valeur de champ invalide (ChampValidationException).
 * IllegalArgumentException reste geree par GlobalExceptionHandler en 400.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AdminExceptionHandler {

    @ExceptionHandler(RessourceIntrouvableException.class)
    public ResponseEntity<ErrorResponse> introuvable(RessourceIntrouvableException ex) {
        return reponse(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(ConflitException.class)
    public ResponseEntity<ErrorResponse> conflit(ConflitException ex) {
        return reponse(HttpStatus.CONFLICT, ex.getMessage());
    }

    /** Profil métier manquant : le message explique à l'utilisateur ce qui lui manque. */
    @ExceptionHandler(HabilitationException.class)
    public ResponseEntity<ErrorResponse> nonHabilite(HabilitationException ex) {
        return reponse(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> refuse(AccessDeniedException ex) {
        return reponse(HttpStatus.FORBIDDEN, "Accès refusé : droits insuffisants.");
    }

    /** Violation d'une regle metier (etat incompatible avec l'action demandee). */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> etatInvalide(IllegalStateException ex) {
        return reponse(HttpStatus.CONFLICT, ex.getMessage());
    }

    /** Route inexistante : 404 explicite au lieu du 500 generique. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> routeInconnue(NoResourceFoundException ex) {
        return reponse(HttpStatus.NOT_FOUND,
                "Route inexistante : " + ex.getResourcePath());
    }

    /**
     * Valeur de champ invalide (regex, options, obligatoire, format fichier...).
     * {@link ChampValidationException} est levee par les services de saisie
     * (ChampValeurService, DocumentService, SoumissionService) et par la
     * validation des formulaires. Sans ce handler, elle tombe dans le
     * ExceptionHandler(Exception.class) de GlobalExceptionHandler qui renvoie
     * 500 -- alors que c'est une erreur de saisie cote client.
     */
    @ExceptionHandler(ChampValidationException.class)
    public ResponseEntity<ErrorResponse> validationEchouee(ChampValidationException ex) {
        return reponse(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    private static ResponseEntity<ErrorResponse> reponse(HttpStatus statut, String message) {
        return ResponseEntity.status(statut)
                .body(new ErrorResponse(statut.value(), message, null, Instant.now()));
    }
}
