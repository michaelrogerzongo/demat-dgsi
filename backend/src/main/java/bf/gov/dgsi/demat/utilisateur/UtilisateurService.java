package bf.gov.dgsi.demat.utilisateur;

import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.service.AuditService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.utilisateur.repo.AffectationRepository;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional
public class UtilisateurService {

    static final String ENTITE = "UTILISATEUR";

    private final UtilisateurRepository repository;
    private final AffectationRepository affectationRepository;
    private final AuditService auditService;

    public UtilisateurService(UtilisateurRepository repository,
                              AffectationRepository affectationRepository,
                              AuditService auditService) {
        this.repository = repository;
        this.affectationRepository = affectationRepository;
        this.auditService = auditService;
    }

    /**
     * Crée ou met à jour l'utilisateur correspondant au jeton Keycloak.
     * Appelé au premier login (ou à chaque login, idempotent).
     * Le "sub" devient l'ID ; le type AGENT/CITOYEN est déduit des rôles realm.
     */
    public Utilisateur synchroniserDepuisJeton(Jwt jwt) {
        if (jwt == null) {
            throw new IllegalArgumentException("Le jeton est obligatoire.");
        }
        String sub = jwt.getSubject();
        if (sub == null || sub.isBlank()) {
            throw new IllegalArgumentException("Le jeton ne contient pas de sub.");
        }
        UUID id = UUID.fromString(sub);
        String nom = nomDepuisJeton(jwt);
        String email = jwt.getClaimAsString("email");
        boolean agent = aRoleAgent(jwt);

        Utilisateur existant = repository.findById(id).orElse(null);
        if (existant != null) {
            boolean modifie = false;
            if (nom != null && !nom.equals(existant.getNom())) {
                existant.setNom(nom);
                modifie = true;
            }
            if (email != null && !email.equals(existant.getEmail())) {
                existant.setEmail(email);
                modifie = true;
            }
            // Un citoyen devenu agent (ou l'inverse) dans Keycloak doit l'être aussi en base,
            // sinon il ne peut pas recevoir d'affectation.
            Utilisateur.TypeUtilisateur type = agent
                    ? Utilisateur.TypeUtilisateur.AGENT : Utilisateur.TypeUtilisateur.CITOYEN;
            if (type != existant.getTypeUtilisateur()) {
                existant.setTypeUtilisateur(type);
                modifie = true;
            }
            if (modifie) {
                existant.setDateModification(Instant.now());
                return repository.save(existant);
            }
            return existant;
        }

        Utilisateur u = new Utilisateur();
        u.setId(id);
        u.setNom(nom != null ? nom : sub);
        u.setEmail(email);
        u.setTypeUtilisateur(agent ? Utilisateur.TypeUtilisateur.AGENT : Utilisateur.TypeUtilisateur.CITOYEN);
        u.setActif(true);
        Utilisateur saved = repository.save(u);

        AuteurInfo auteur = new AuteurInfo(id.toString(), u.getNom(), "SYSTEM", null, null);
        auditService.enregistrerSucces(ENTITE, saved.getId(), "SYNCHRONISATION_KEYCLOAK", null,
                AuditService.jsonObjet("nom", u.getNom(),
                        "typeUtilisateur", u.getTypeUtilisateur().name()),
                auteur);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<UtilisateurDto.Vue> lister(Utilisateur.TypeUtilisateur type) {
        List<Utilisateur> utilisateurs = type == null
                ? repository.findAll()
                : repository.findByTypeUtilisateur(type);
        List<UtilisateurDto.Vue> vues = new ArrayList<>();
        for (Utilisateur u : utilisateurs) {
            vues.add(vue(u));
        }
        return vues;
    }

    @Transactional(readOnly = true)
    public UtilisateurDto.Vue consulter(UUID id) {
        return vue(trouver(id));
    }

    public UtilisateurDto.Vue modifier(UUID id, UtilisateurDto.Modification demande, AuteurInfo auteur) {
        Utilisateur u = trouver(id);
        String nom = exigerTexte(demande.nom(), "Le nom est obligatoire.");

        if (demande.email() != null && !demande.email().isBlank()) {
            repository.findByEmail(demande.email().trim()).ifPresent(autre -> {
                if (!autre.getId().equals(id)) {
                    throw new ConflitException("L'e-mail '" + demande.email() + "' est déjà utilisé.");
                }
            });
        }

        String ancien = AuditService.jsonObjet("nom", u.getNom(), "email", u.getEmail(),
                "telephone", u.getTelephone());
        u.setNom(nom);
        u.setEmail(demande.email() == null || demande.email().isBlank() ? null : demande.email().trim());
        u.setTelephone(demande.telephone());
        u.setDateNaissance(demande.dateNaissance());
        u.setDateModification(Instant.now());
        Utilisateur saved = repository.save(u);

        auditService.enregistrerSucces(ENTITE, saved.getId(), "MODIFICATION", ancien,
                AuditService.jsonObjet("nom", u.getNom(), "email", u.getEmail(),
                        "telephone", u.getTelephone()),
                auteur);
        return vue(saved);
    }

    public UtilisateurDto.Vue changerActivation(UUID id, boolean actif, AuteurInfo auteur) {
        Utilisateur u = trouver(id);
        boolean avant = Boolean.TRUE.equals(u.getActif());
        if (avant == actif) {
            return vue(u);
        }
        u.setActif(actif);
        u.setDateModification(Instant.now());
        Utilisateur saved = repository.save(u);

        auditService.enregistrerSucces(ENTITE, saved.getId(),
                actif ? "ACTIVATION" : "DESACTIVATION",
                AuditService.jsonObjet("actif", avant), AuditService.jsonObjet("actif", actif), auteur);
        return vue(saved);
    }

    private Utilisateur trouver(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("L'identifiant de l'utilisateur est obligatoire.");
        }
        return repository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Utilisateur introuvable : " + id));
    }

    private UtilisateurDto.Vue vue(Utilisateur u) {
        List<UtilisateurDto.AffectationVue> affs = affectationRepository.findByUtilisateurId(u.getId())
                .stream()
                .map(a -> new UtilisateurDto.AffectationVue(
                        a.getId(),
                        a.getOrganisation().getId(),
                        a.getOrganisation().getNom(),
                        a.getProfil().getId(),
                        a.getProfil().getCode(),
                        a.getProfil().getNom(),
                        Boolean.TRUE.equals(a.getActive())))
                .toList();
        return new UtilisateurDto.Vue(u.getId(), u.getNom(), u.getEmail(), u.getTelephone(),
                u.getTypeUtilisateur().name(), u.getNumeroCnib(), u.getDateNaissance(),
                Boolean.TRUE.equals(u.getActif()), u.getDateCreation(), affs);
    }

    private static String nomDepuisJeton(Jwt jwt) {
        String prenom = jwt.getClaimAsString("given_name");
        String famille = jwt.getClaimAsString("family_name");
        if (prenom != null && famille != null) {
            return (prenom + " " + famille).trim();
        }
        String pref = jwt.getClaimAsString("preferred_username");
        return (pref != null && !pref.isBlank()) ? pref : null;
    }

    private static boolean aRoleAgent(Jwt jwt) {
        Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
        if (realm == null) {
            return false;
        }
        Object roles = realm.get("roles");
        if (!(roles instanceof Collection<?> liste)) {
            return false;
        }
        for (Object r : liste) {
            String s = String.valueOf(r);
            if (s.equals("ROLE_AGENT") || s.equals("ROLE_ADMIN") || s.equals("ROLE_SUPER_ADMIN")) {
                return true;
            }
        }
        return false;
    }

    private static String exigerTexte(String valeur, String message) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        String propre = valeur.trim();
        if (propre.length() > 255) {
            throw new IllegalArgumentException("Le nom dépasse 255 caractères.");
        }
        return propre;
    }
}
