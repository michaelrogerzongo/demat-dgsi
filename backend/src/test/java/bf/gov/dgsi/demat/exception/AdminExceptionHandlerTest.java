package bf.gov.dgsi.demat.exception;

import bf.gov.dgsi.demat.exception.GlobalExceptionHandler.ErrorResponse;
import bf.gov.dgsi.demat.service.ChampValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminExceptionHandlerTest {

    private AdminExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new AdminExceptionHandler();
    }

    @Test
    void ressourceIntrouvableRenvoie404() {
        ResponseEntity<ErrorResponse> r = handler.introuvable(
                new RessourceIntrouvableException("Procédure inconnue"));
        assertEquals(HttpStatus.NOT_FOUND, r.getStatusCode());
        assertNotNull(r.getBody());
        assertEquals(404, r.getBody().getStatus());
        assertEquals("Procédure inconnue", r.getBody().getMessage());
    }

    @Test
    void conflitRenvoie409() {
        ResponseEntity<ErrorResponse> r = handler.conflit(
                new ConflitException("Version déjà utilisée"));
        assertEquals(HttpStatus.CONFLICT, r.getStatusCode());
        assertNotNull(r.getBody());
        assertEquals("Version déjà utilisée", r.getBody().getMessage());
    }

    @Test
    void accesRefuseRenvoie403() {
        ResponseEntity<ErrorResponse> r = handler.refuse(
                new AccessDeniedException("forbidden"));
        assertEquals(HttpStatus.FORBIDDEN, r.getStatusCode());
        assertNotNull(r.getBody());
        assertTrue(r.getBody().getMessage().contains("Accès refusé"));
    }

    @Test
    void etatInvalideRenvoie409() {
        ResponseEntity<ErrorResponse> r = handler.etatInvalide(
                new IllegalStateException("Transition impossible"));
        assertEquals(HttpStatus.CONFLICT, r.getStatusCode());
        assertNotNull(r.getBody());
        assertEquals("Transition impossible", r.getBody().getMessage());
    }

    @Test
    void champValidationExceptionRenvoie400() {
        ChampValidationException ex = new ChampValidationException(
                List.of("Le nom est invalide", "L'email est invalide"));
        ResponseEntity<ErrorResponse> r = handler.validationEchouee(ex);
        assertEquals(HttpStatus.BAD_REQUEST, r.getStatusCode());
        assertNotNull(r.getBody());
        assertEquals(400, r.getBody().getStatus());
        assertTrue(r.getBody().getMessage().contains("Le nom est invalide"));
        assertTrue(r.getBody().getMessage().contains("L'email est invalide"));
    }

    @Test
    void champValidationExceptionAvecUneSeuleErreurRenvoie400() {
        ChampValidationException ex = new ChampValidationException(
                List.of("Format email invalide"));
        ResponseEntity<ErrorResponse> r = handler.validationEchouee(ex);
        assertEquals(HttpStatus.BAD_REQUEST, r.getStatusCode());
        assertNotNull(r.getBody());
        assertEquals("Format email invalide", r.getBody().getMessage());
    }
}
