package bf.gov.dgsi.demat.security;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Extrait le contexte d'autorisation du jeton Keycloak et vérifie les droits
 * d'accès aux ressources. Aucun client ne doit décider qui il est :
 * tout vient du JWT.
 *
 * Rôles reconnus :
 * - ROLE_CITOYEN : accès à ses propres dossiers uniquement
 * - ROLE_AGENT, ROLE_ADMIN, ROLE_SUPER_ADMIN : en plus, les dossiers des opérations qui leur sont
 *   confiées et des procédures qu'ils pilotent (voir HabilitationService). Aucun rôle ne voit tout.
 */
@Service
public class ContexteUtilisateurService {

    public record Contexte(String id, String nom, boolean citoyen, boolean agent, boolean admin, boolean superAdmin) {
        public boolean personnel() { return agent || admin || superAdmin; }
    }

    private final HabilitationService habilitation;

    public ContexteUtilisateurService(HabilitationService habilitation) {
        this.habilitation = habilitation;
    }

    public Contexte extraire(Authentication authentication) {
        if (authentication == null) {
            throw new AccessDeniedException("Authentification requise.");
        }
        String id = authentication.getName();
        String nom = id;
        boolean citoyen = false, agent = false, admin = false, superAdmin = false;

        if (authentication.getPrincipal() instanceof Jwt jwt) {
            String sub = jwt.getSubject();
            if (sub != null && !sub.isBlank()) id = sub;
            String pref = jwt.getClaimAsString("preferred_username");
            if (pref != null && !pref.isBlank()) nom = pref;

            Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
            if (realm != null && realm.get("roles") instanceof Collection<?> roles) {
                for (Object r : roles) {
                    String s = String.valueOf(r);
                    switch (s) {
                        case "ROLE_CITOYEN" -> citoyen = true;
                        case "ROLE_AGENT" -> agent = true;
                        case "ROLE_ADMIN" -> admin = true;
                        case "ROLE_SUPER_ADMIN" -> superAdmin = true;
                    }
                }
            }
        }
        return new Contexte(id, nom, citoyen, agent, admin, superAdmin);
    }

    /** Chacun lit ses propres dossiers ; un agent ou un manager lit aussi ceux qui lui sont confiés. */
    public void exigerAccesDossier(Dossier dossier, Contexte ctx) {
        if (dossier == null) throw new RessourceIntrouvableException("Dossier introuvable.");
        if (!peutLire(dossier, ctx)) {
            throw new AccessDeniedException("Vous n'avez pas accès à ce dossier.");
        }
    }

    /** Télécharger un fichier demande l'accès au dossier, et un dossier refusé ne donne aucun fichier. */
    public void exigerTelechargement(Dossier dossier, Contexte ctx) {
        exigerAccesDossier(dossier, ctx);
        if (dossier.getStatut() == StatutDossier.REFUSE) {
            throw new AccessDeniedException("Ce dossier a été refusé : ses fichiers ne peuvent pas être téléchargés.");
        }
    }

    /** Un usager ne peut agir que sur ses propres dossiers. */
    public void exigerProprietaireSiCitoyen(Dossier dossier, Contexte ctx) {
        if (dossier == null || !peutLire(dossier, ctx)) {
            throw new AccessDeniedException("Vous n'êtes pas le propriétaire de ce dossier.");
        }
    }

    public List<Dossier> dossiersLisibles(List<Dossier> dossiers, Contexte ctx) {
        return dossiers.stream().filter(d -> peutLire(d, ctx)).toList();
    }

    private boolean peutLire(Dossier dossier, Contexte ctx) {
        return ctx.id().equals(dossier.getUsagerId())
                || (ctx.personnel() && habilitation.peutLire(dossier, ctx.id()));
    }
}
