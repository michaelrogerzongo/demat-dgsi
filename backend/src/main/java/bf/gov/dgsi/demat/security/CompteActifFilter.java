package bf.gov.dgsi.demat.security;

import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Refuse les comptes désactivés en base, même si leur jeton Keycloak est encore valide.
 * Un utilisateur encore inconnu en base passe : il sera créé par /moi/synchroniser.
 */
public class CompteActifFilter extends OncePerRequestFilter {

    private final UtilisateurRepository utilisateurRepository;

    public CompteActifFilter(UtilisateurRepository utilisateurRepository) {
        this.utilisateurRepository = utilisateurRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (estDesactive(SecurityContextHolder.getContext().getAuthentication())) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("{\"status\":403,\"message\":\"Votre compte est désactivé.\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean estDesactive(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)
                || jwt.getSubject() == null) {
            return false;
        }
        try {
            return utilisateurRepository.findById(UUID.fromString(jwt.getSubject()))
                    .map(u -> !Boolean.TRUE.equals(u.getActif()))
                    .orElse(false);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
