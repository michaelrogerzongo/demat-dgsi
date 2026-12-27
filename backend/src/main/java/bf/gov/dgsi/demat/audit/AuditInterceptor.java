package bf.gov.dgsi.demat.audit;

import bf.gov.dgsi.demat.service.AuditService;
import bf.gov.dgsi.demat.service.AuditService.AuditEvent;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Set;
import java.util.UUID;

/**
 * Trace chaque requête mutante (POST, PUT, PATCH, DELETE) dans la table d'audit.
 * Une erreur d'écriture de l'audit ne doit jamais faire échouer la requête.
 */
@Component
public class AuditInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(AuditInterceptor.class);

    private static final Set<String> METHODES_AUDITEES = Set.of("POST", "PUT", "PATCH", "DELETE");
    private static final int MAX_AUTEUR_ID = 100;     // audits.auteur_id
    private static final int MAX_CORRELATION = 100;   // audits.correlation_id

    @Autowired
    private AuditService auditService;

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        String method = request.getMethod();
        if (method == null || !METHODES_AUDITEES.contains(method)) {
            return;
        }

        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            // Spring Security fournit un jeton "anonyme" non nul pour les requêtes non authentifiées
            boolean authentifie = auth != null
                    && auth.isAuthenticated()
                    && !(auth instanceof AnonymousAuthenticationToken);

            String userId = authentifie ? tronquer(auth.getName(), MAX_AUTEUR_ID) : "ANONYME";
            String auteurType = authentifie ? typeAuteur(auth) : "SYSTEM";
            int statut = response.getStatus();
            boolean succes = ex == null && statut < 400;

            // L'URI va dans le JSON : la colonne "action" est limitée à 30 caractères.
            // La chaîne de requête est volontairement exclue (elle peut contenir des jetons).
            String detail = AuditService.jsonObjet(
                    "uri", request.getRequestURI(),
                    "statutHttp", statut);

            AuteurInfo auteur = new AuteurInfo(userId, null, auteurType,
                    request.getRemoteAddr(), request.getHeader("User-Agent"));

            auditService.enregistrer(new AuditEvent(
                    "API_REQUEST",
                    UUID.randomUUID(), // Temporaire : pas d'entité métier identifiée à ce niveau
                    "HTTP_" + method,
                    null,
                    detail,
                    auteur,
                    succes,
                    ex != null ? ex.getMessage() : null,
                    null,
                    tronquer(request.getHeader("X-Correlation-Id"), MAX_CORRELATION)));
        } catch (RuntimeException e) {
            log.warn("Échec de l'écriture de l'audit pour {} {} : {}",
                    method, request.getRequestURI(), e.getMessage());
        }
    }

    /**
     * Déduit le type d'auteur à partir des rôles du jeton Keycloak :
     * ROLE_AGENT/ADMIN/SUPER_ADMIN -> "AGENT", ROLE_CITOYEN -> "USAGER",
     * sinon "USAGER" par défaut (mieux que "AGENT" qui masquait les citoyens).
     */
    private static String typeAuteur(Authentication auth) {
        if (auth.getPrincipal() instanceof Jwt jwt) {
            java.util.Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
            if (realm != null && realm.get("roles") instanceof java.util.Collection<?> roles) {
                boolean agent = false;
                boolean citoyen = false;
                for (Object r : roles) {
                    String s = String.valueOf(r);
                    switch (s) {
                        case "ROLE_AGENT", "ROLE_ADMIN", "ROLE_SUPER_ADMIN" -> agent = true;
                        case "ROLE_CITOYEN" -> citoyen = true;
                    }
                }
                if (agent) return "AGENT";
                if (citoyen) return "USAGER";
            }
            return "USAGER";
        }
        // Compat : UsernamePasswordAuthenticationToken (tests, auth basic)
        boolean agent = auth.getAuthorities().stream()
                .anyMatch(a -> {
                    String s = a.getAuthority();
                    return s.equals("ROLE_AGENT") || s.equals("ROLE_ADMIN") || s.equals("ROLE_SUPER_ADMIN");
                });
        return agent ? "AGENT" : "USAGER";
    }

    private static String tronquer(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
