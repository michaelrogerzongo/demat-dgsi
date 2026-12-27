package bf.gov.dgsi.demat.security;

import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CompteActifFilterTest {

    private final UtilisateurRepository repository = mock(UtilisateurRepository.class);
    private final UUID id = UUID.randomUUID();

    @AfterEach
    void nettoyer() {
        SecurityContextHolder.clearContext();
    }

    private int statutPour(Utilisateur utilisateur) throws Exception {
        when(repository.findById(id)).thenReturn(Optional.ofNullable(utilisateur));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                Jwt.withTokenValue("t").header("alg", "none").subject(id.toString()).build()));
        MockHttpServletResponse reponse = new MockHttpServletResponse();
        new CompteActifFilter(repository)
                .doFilter(new MockHttpServletRequest(), reponse, new MockFilterChain());
        return reponse.getStatus();
    }

    private static Utilisateur utilisateur(boolean actif) {
        Utilisateur u = new Utilisateur();
        u.setActif(actif);
        return u;
    }

    @Test
    void compteDesactiveRecoit403() throws Exception {
        assertEquals(403, statutPour(utilisateur(false)));
    }

    @Test
    void compteActifOuInconnuPasse() throws Exception {
        assertEquals(200, statutPour(utilisateur(true)));
        assertEquals(200, statutPour(null));
    }
}
