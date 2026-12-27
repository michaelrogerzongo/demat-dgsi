package bf.gov.dgsi.demat.audit;

import bf.gov.dgsi.demat.service.AuditService;
import bf.gov.dgsi.demat.service.AuditService.AuditEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditInterceptorTest {

    @Mock
    private AuditService auditService;

    @InjectMocks
    private AuditInterceptor interceptor;

    @AfterEach
    void nettoyer() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequest requete(String method, String uri) {
        MockHttpServletRequest r = new MockHttpServletRequest(method, uri);
        r.setRemoteAddr("10.0.0.5");
        r.addHeader("User-Agent", "JUnit");
        return r;
    }

    private MockHttpServletResponse reponse(int statut) {
        MockHttpServletResponse r = new MockHttpServletResponse();
        r.setStatus(statut);
        return r;
    }

    private void authentifier(String nom) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(nom, "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_AGENT"))));
    }

    private AuditEvent evenementEnregistre() {
        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditService).enregistrer(captor.capture());
        return captor.getValue();
    }

    @Test
    void uneRequeteGetNEstPasAuditee() {
        interceptor.afterCompletion(requete("GET", "/api/dossiers"), reponse(200), null, null);

        verifyNoInteractions(auditService);
    }

    @Test
    void unPostAuthentifieEstAudite() {
        authentifier("agent1");

        interceptor.afterCompletion(requete("POST", "/api/dossiers"), reponse(201), null, null);

        AuditEvent e = evenementEnregistre();
        assertEquals("API_REQUEST", e.entiteType());
        assertEquals("HTTP_POST", e.action());
        assertEquals("agent1", e.auteur().id());
        assertEquals("AGENT", e.auteur().type());
        assertEquals("10.0.0.5", e.auteur().ipAdresse());
        assertEquals("JUnit", e.auteur().userAgent());
        assertTrue(e.succes());
        assertNull(e.messageErreur());
        assertEquals("{\"uri\":\"/api/dossiers\",\"statutHttp\":201}", e.nouvelleValeurJson());
    }

    @Test
    void uneUriLongueNeDepassePasLaColonneAction() {
        authentifier("agent1");
        String uri = "/api/dossiers/123e4567-e89b-12d3-a456-426614174000/transitions/EN_INSTRUCTION";

        interceptor.afterCompletion(requete("PATCH", uri), reponse(200), null, null);

        AuditEvent e = evenementEnregistre();
        assertTrue(e.action().length() <= 30);
        assertTrue(e.nouvelleValeurJson().contains(uri));
    }

    @Test
    void unAnonymeNEstPasConsidereCommeUnAgent() {
        SecurityContextHolder.getContext().setAuthentication(
                new AnonymousAuthenticationToken("cle", "anonymousUser",
                        List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));

        interceptor.afterCompletion(requete("POST", "/api/dossiers"), reponse(401), null, null);

        AuditEvent e = evenementEnregistre();
        assertEquals("ANONYME", e.auteur().id());
        assertEquals("SYSTEM", e.auteur().type());
        assertFalse(e.succes());
    }

    @Test
    void sansAuthentificationLAuteurEstAnonyme() {
        interceptor.afterCompletion(requete("DELETE", "/api/dossiers/1"), reponse(204), null, null);

        AuditEvent e = evenementEnregistre();
        assertEquals("ANONYME", e.auteur().id());
        assertEquals("HTTP_DELETE", e.action());
    }

    @Test
    void unStatutErreurOuUneExceptionMarquentLEchec() {
        authentifier("agent1");

        interceptor.afterCompletion(requete("PUT", "/api/dossiers/1"), reponse(200), null,
                new IllegalStateException("boom"));

        AuditEvent e = evenementEnregistre();
        assertFalse(e.succes());
        assertEquals("boom", e.messageErreur());
    }

    @Test
    void unStatutHttp500EstUnEchecMemeSansException() {
        authentifier("agent1");

        interceptor.afterCompletion(requete("POST", "/api/dossiers"), reponse(500), null, null);

        assertFalse(evenementEnregistre().succes());
    }

    @Test
    void unNomDAuteurTropLongEstTronque() {
        authentifier("x".repeat(150));

        interceptor.afterCompletion(requete("POST", "/api/dossiers"), reponse(200), null, null);

        assertEquals(100, evenementEnregistre().auteur().id().length());
    }

    @Test
    void uneErreurDAuditNeFaitPasEchouerLaRequete() {
        authentifier("agent1");
        when(auditService.enregistrer(any())).thenThrow(new IllegalStateException("base indisponible"));

        assertDoesNotThrow(() ->
                interceptor.afterCompletion(requete("POST", "/api/dossiers"), reponse(200), null, null));
    }

    @Test
    void citoyenEstMarqueUsager() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("citoyen1", "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_CITOYEN"))));

        interceptor.afterCompletion(requete("POST", "/api/dossiers"), reponse(201), null, null);

        AuditEvent e = evenementEnregistre();
        assertEquals("USAGER", e.auteur().type());
    }

    @Test
    void anonymeEstMarqueSystem() {
        SecurityContextHolder.getContext().setAuthentication(
                new AnonymousAuthenticationToken("key", "anonymous",
                        List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));

        interceptor.afterCompletion(requete("POST", "/api/verification/INCONNU"), reponse(200), null, null);

        AuditEvent e = evenementEnregistre();
        assertEquals("SYSTEM", e.auteur().type());
    }
}