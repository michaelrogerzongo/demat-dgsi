package bf.gov.dgsi.demat.security;

import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.organisation.OrganisationDto;
import bf.gov.dgsi.demat.organisation.Profil;
import bf.gov.dgsi.demat.organisation.repo.OrganisationRepository;
import bf.gov.dgsi.demat.organisation.repo.ProfilRepository;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.utilisateur.Affectation;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.utilisateur.UtilisateurDto;
import bf.gov.dgsi.demat.utilisateur.repo.AffectationRepository;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Qui administre quoi (rapport Deliacte, chapitres 2.2 et 4.3). La délégation se fait en cascade :
 * - le super administrateur gère les organisations et nomme leurs administrateurs ;
 * - l'administrateur d'organisation crée les procédures de son organisation et nomme les managers ;
 * - le manager configure ses procédures, affecte les agents et publie.
 *
 * Seul le super administrateur vient de Keycloak. Les autres rôles viennent des profils en base
 * et valent pour l'organisation du profil et celles qui lui sont rattachées.
 *
 * Utilisé dans les @PreAuthorize sous le nom « droits ».
 */
@Component("droits")
@Transactional(readOnly = true)
public class DroitsAdministration {

    private final UtilisateurRepository utilisateurs;
    private final AffectationRepository affectations;
    private final ProcedureRepository procedures;
    private final OrganisationRepository organisations;
    private final ProfilRepository profils;

    public DroitsAdministration(UtilisateurRepository utilisateurs, AffectationRepository affectations,
                                ProcedureRepository procedures, OrganisationRepository organisations,
                                ProfilRepository profils) {
        this.utilisateurs = utilisateurs;
        this.affectations = affectations;
        this.procedures = procedures;
        this.organisations = organisations;
        this.profils = profils;
    }

    public boolean superAdmin() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.getAuthorities().stream()
                .anyMatch(r -> "ROLE_SUPER_ADMIN".equals(r.getAuthority()));
    }

    // ------------------------------------------------------------ organisations

    public boolean administreOrganisation(UUID organisationId) {
        return organisationId != null && organisations.findById(organisationId)
                .map(this::administre).orElse(false);
    }

    /** L'arbre complet pour le super administrateur, les branches administrées pour les autres. */
    public List<OrganisationDto.Vue> organisationsVisibles(List<OrganisationDto.Vue> arbre) {
        if (superAdmin()) return arbre;
        List<OrganisationDto.Vue> visibles = new ArrayList<>();
        collecter(arbre, organisationsDuProfil(Profil.ADMIN_ORGANISATION), visibles);
        return visibles;
    }

    private static void collecter(List<OrganisationDto.Vue> noeuds, Set<UUID> gardees,
                                  List<OrganisationDto.Vue> resultat) {
        for (OrganisationDto.Vue n : noeuds) {
            if (gardees.contains(n.id())) resultat.add(n);
            else collecter(n.enfants(), gardees, resultat);
        }
    }

    // ------------------------------------------------------------ procédures

    public boolean voirProcedures() {
        return superAdmin() || !organisationsDuProfil(Profil.ADMIN_ORGANISATION).isEmpty()
                || !organisationsDuProfil(Profil.RESPONSABLE_PROCEDURE).isEmpty()
                || procedures.existsByResponsableId(moi());
    }

    public boolean voirProcedure(String code) {
        return voir(trouver(code));
    }

    /** Libellé, description, manager : l'administrateur de l'organisation. */
    public boolean administrerProcedure(String code) {
        return administre(trouver(code));
    }

    /** Opérations, champs, agents, publication : le manager de la procédure. */
    public boolean configurerProcedure(String code) {
        return configure(trouver(code));
    }

    /** Une procédure sans organisation est rattachée par le super administrateur, qui ne nomme pas le manager. */
    public boolean rattacherProcedure(String code, UUID organisationId, UUID responsableId) {
        Procedure p = trouver(code);
        if (!administre(p)) return false;
        UUID actuel = p.getResponsable() == null ? null : p.getResponsable().getId();
        boolean memeResponsable = responsableId == null || responsableId.equals(actuel);
        if (p.getOrganisation() == null) return memeResponsable;
        return administreOrganisation(organisationId) && (memeResponsable || peutNommer(responsableId));
    }

    public List<Procedure> proceduresVisibles(List<Procedure> toutes) {
        return toutes.stream().filter(this::voir).toList();
    }

    public boolean administre(Procedure p) {
        if (p == null) return false;
        return p.getOrganisation() == null ? superAdmin() : administre(p.getOrganisation());
    }

    public boolean configure(Procedure p) {
        UUID moi = moi();
        return p != null && moi != null && p.getResponsable() != null
                && moi.equals(p.getResponsable().getId())
                && (p.getOrganisation() == null
                    || aProfilSur(p.getOrganisation(), Profil.RESPONSABLE_PROCEDURE));
    }

    private boolean voir(Procedure p) {
        return p != null && (superAdmin() || administre(p) || configure(p));
    }

    private Procedure trouver(String code) {
        return code == null ? null : procedures.findByCode(code.trim().toUpperCase(Locale.ROOT));
    }

    // ------------------------------------------------------------ modèles de documents

    /** Mes organisations et celles qui en dépendent, comme administrateur ou manager. */
    public Set<UUID> organisationsDesModeles() {
        return perimetre();
    }

    public boolean gererModeles(UUID organisationId) {
        return organisationId != null && perimetre().contains(organisationId);
    }

    /** Une organisation utilise aussi les modèles de celles dont elle dépend. */
    public boolean utiliserModeles(UUID organisationId) {
        Set<UUID> miennes = perimetre();
        if (miennes.contains(organisationId)) return true;
        for (UUID id : miennes) {
            Set<UUID> vues = new HashSet<>();
            for (Organisation o = organisations.findById(id).orElse(null); o != null && vues.add(o.getId()); o = o.getParent()) {
                if (o.getId().equals(organisationId)) return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------ utilisateurs et profils

    /**
     * Le super administrateur voit tout le monde. Les autres voient seulement les agents placés dans
     * leur organisation ou celles qui en dépendent. Quelqu'un sans organisation n'est vu que du super
     * administrateur, qui le place. Jamais les citoyens.
     */
    public List<UtilisateurDto.Vue> utilisateursVisibles(List<UtilisateurDto.Vue> tous) {
        if (superAdmin()) return tous;
        Set<UUID> perimetre = perimetre();
        return tous.stream().filter(u -> visible(u, perimetre)).toList();
    }

    public boolean voirUtilisateur(UtilisateurDto.Vue u) {
        return superAdmin() || visible(u, perimetre());
    }

    private static boolean visible(UtilisateurDto.Vue u, Set<UUID> perimetre) {
        if (perimetre.isEmpty() || !Utilisateur.TypeUtilisateur.AGENT.name().equals(u.typeUtilisateur())) {
            return false;
        }
        return u.affectations().stream()
                .anyMatch(a -> a.active() && perimetre.contains(a.organisationId()));
    }

    /** Donner un rôle, une procédure ou une opération à quelqu'un : il doit être dans mon organisation. */
    public boolean peutNommer(UUID utilisateurId) {
        if (utilisateurId == null) return false;
        if (superAdmin()) return true;
        Set<UUID> perimetre = perimetre();
        return affectations.findByUtilisateurIdAndActiveTrue(utilisateurId).stream()
                .anyMatch(a -> perimetre.contains(a.getOrganisation().getId()));
    }

    /** Modifier ou désactiver un compte : il doit appartenir entièrement à mon organisation. */
    public boolean gererUtilisateur(UUID id) {
        if (id == null || id.equals(moi())) return false;
        if (superAdmin()) return true;
        List<Affectation> actives = affectations.findByUtilisateurIdAndActiveTrue(id);
        return !actives.isEmpty() && actives.stream().allMatch(a ->
                administre(a.getOrganisation()) && !Profil.ADMIN_ORGANISATION.equals(a.getProfil().getCode()));
    }

    public boolean donnerProfil(UUID organisationId, UUID profilId) {
        return profilId != null && profils.findById(profilId)
                .map(p -> donner(p.getCode(), organisationId)).orElse(false);
    }

    public boolean retirerProfil(UUID affectationId) {
        return affectations.findById(affectationId)
                .map(a -> donner(a.getProfil().getCode(), a.getOrganisation().getId())).orElse(false);
    }

    private boolean donner(String codeProfil, UUID organisationId) {
        return switch (codeProfil) {
            case Profil.ADMIN_ORGANISATION -> superAdmin();
            case Profil.INTERVENANT -> superAdmin() || administreOrganisation(organisationId);
            case Profil.RESPONSABLE_PROCEDURE -> administreOrganisation(organisationId);
            default -> false; // SUPER_ADMIN se donne dans Keycloak
        };
    }

    // ------------------------------------------------------------ outils

    private boolean administre(Organisation o) {
        return aProfilSur(o, Profil.ADMIN_ORGANISATION);
    }

    /** Le profil est actif sur l'organisation ou sur l'une de ses organisations parentes. */
    private boolean aProfilSur(Organisation organisation, String codeProfil) {
        Set<UUID> miennes = organisationsDuProfil(codeProfil);
        Set<UUID> vues = new HashSet<>();
        for (Organisation o = organisation; o != null && vues.add(o.getId()); o = o.getParent()) {
            if (miennes.contains(o.getId())) return true;
        }
        return false;
    }

    private Set<UUID> organisationsDuProfil(String codeProfil) {
        Set<UUID> ids = new HashSet<>();
        UUID moi = moi();
        if (moi == null) return ids;
        for (Affectation a : affectations.findByUtilisateurIdAndActiveTrue(moi)) {
            if (codeProfil.equals(a.getProfil().getCode())) ids.add(a.getOrganisation().getId());
        }
        return ids;
    }

    /** Organisations où j'administre ou pilote des procédures, avec toutes celles qui en dépendent. */
    private Set<UUID> perimetre() {
        Set<UUID> ids = organisationsDuProfil(Profil.ADMIN_ORGANISATION);
        ids.addAll(organisationsDuProfil(Profil.RESPONSABLE_PROCEDURE));
        List<UUID> aVisiter = new ArrayList<>(ids);
        while (!aVisiter.isEmpty()) {
            for (Organisation fille : organisations.findByParentId(aVisiter.remove(0))) {
                if (ids.add(fille.getId())) aVisiter.add(fille.getId());
            }
        }
        return ids;
    }

    /** Null si le compte est inconnu en base ou désactivé : il n'a alors aucun droit. */
    private UUID moi() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null) return null;
        try {
            return utilisateurs.findById(UUID.fromString(a.getName()))
                    .filter(u -> Boolean.TRUE.equals(u.getActif())).map(Utilisateur::getId).orElse(null);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
