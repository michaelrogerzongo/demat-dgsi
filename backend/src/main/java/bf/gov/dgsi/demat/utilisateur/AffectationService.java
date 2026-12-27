package bf.gov.dgsi.demat.utilisateur;

import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.organisation.Profil;
import bf.gov.dgsi.demat.organisation.repo.OrganisationRepository;
import bf.gov.dgsi.demat.organisation.repo.ProfilRepository;
import bf.gov.dgsi.demat.service.AuditService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.utilisateur.repo.AffectationRepository;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationIntervenantRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.security.HabilitationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class AffectationService {

    static final String ENTITE = "AFFECTATION";

    private final AffectationRepository repository;
    private final UtilisateurRepository utilisateurRepository;
    private final OrganisationRepository organisationRepository;
    private final ProfilRepository profilRepository;
    private final AuditService auditService;
    private final HabilitationService habilitation;
    private final OperationIntervenantRepository intervenants;
    private final ProcedureRepository procedures;

    public AffectationService(AffectationRepository repository,
                              UtilisateurRepository utilisateurRepository,
                              OrganisationRepository organisationRepository,
                              ProfilRepository profilRepository,
                              AuditService auditService,
                              HabilitationService habilitation,
                              OperationIntervenantRepository intervenants,
                              ProcedureRepository procedures) {
        this.procedures = procedures;
        this.intervenants = intervenants;
        this.habilitation = habilitation;
        this.repository = repository;
        this.utilisateurRepository = utilisateurRepository;
        this.organisationRepository = organisationRepository;
        this.profilRepository = profilRepository;
        this.auditService = auditService;
    }

    public AffectationDto.Vue creer(AffectationDto.Creation demande, AuteurInfo auteur) {
        if (demande == null) {
            throw new IllegalArgumentException("La demande est obligatoire.");
        }
        Utilisateur utilisateur = utilisateurRepository.findById(demande.utilisateurId())
                .orElseThrow(() -> new RessourceIntrouvableException("Utilisateur introuvable : " + demande.utilisateurId()));
        Organisation organisation = organisationRepository.findById(demande.organisationId())
                .orElseThrow(() -> new RessourceIntrouvableException("Organisation introuvable : " + demande.organisationId()));
        Profil profil = profilRepository.findById(demande.profilId())
                .orElseThrow(() -> new RessourceIntrouvableException("Profil introuvable : " + demande.profilId()));

        if (utilisateur.getTypeUtilisateur() == Utilisateur.TypeUtilisateur.CITOYEN) {
            throw new IllegalStateException("Un citoyen ne peut pas recevoir d'affectation.");
        }
        if (!Boolean.TRUE.equals(organisation.getActive())) {
            throw new IllegalStateException("L'organisation est désactivée.");
        }

        // Un seul rôle par organisation : agent simple ou administrateur. Le nouveau remplace l'autre.
        if (Profil.INTERVENANT.equals(profil.getCode())) {
            retirer(utilisateur, organisation, Profil.ADMIN_ORGANISATION, auteur);
        } else if (Profil.ADMIN_ORGANISATION.equals(profil.getCode())) {
            retirer(utilisateur, organisation, Profil.INTERVENANT, auteur);
        }

        List<Affectation> existantes = repository.findByUtilisateurId(utilisateur.getId()).stream()
                .filter(a -> a.getOrganisation().getId().equals(organisation.getId())
                        && a.getProfil().getId().equals(profil.getId()))
                .toList();
        if (!existantes.isEmpty()) {
            Affectation a = existantes.get(0);
            if (Boolean.TRUE.equals(a.getActive())) {
                throw new ConflitException("Cet utilisateur a déjà ce profil dans cette organisation.");
            }
            a.setActive(true);
            a.setDateModification(Instant.now());
            Affectation saved = repository.save(a);
            auditService.enregistrerSucces(ENTITE, saved.getId(), "REACTIVATION", null,
                    AuditService.jsonObjet("utilisateurId", utilisateur.getId().toString(),
                            "organisationId", organisation.getId().toString(),
                            "profilCode", profil.getCode()),
                    auteur);
            return vue(saved);
        }

        Affectation a = new Affectation();
        a.setUtilisateur(utilisateur);
        a.setOrganisation(organisation);
        a.setProfil(profil);
        a.setActive(true);
        Affectation saved = repository.save(a);

        auditService.enregistrerSucces(ENTITE, saved.getId(), "CREATION", null,
                AuditService.jsonObjet("utilisateurId", utilisateur.getId().toString(),
                        "organisationId", organisation.getId().toString(),
                        "profilCode", profil.getCode()),
                auteur);
        return vue(saved);
    }

    /** Nommer quelqu'un lui donne le profil correspondant, sans démarche séparée. */
    public void donnerSiAbsent(Utilisateur utilisateur, Organisation organisation, String codeProfil,
                               AuteurInfo auteur) {
        if (!Boolean.TRUE.equals(utilisateur.getActif())) {
            throw new IllegalStateException("L'utilisateur « " + utilisateur.getNom() + " » est désactivé.");
        }
        if (organisation != null && !habilitation.possedeProfil(utilisateur.getId(), organisation, codeProfil)) {
            // Le manager qui associe un agent ne doit pas retirer son rôle à un administrateur
            if (Profil.INTERVENANT.equals(codeProfil)
                    && habilitation.possedeProfil(utilisateur.getId(), organisation, Profil.ADMIN_ORGANISATION)) {
                throw new ConflitException("« " + utilisateur.getNom() + " » est administrateur de l'organisation : "
                        + "il ne peut pas être aussi agent.");
            }
            creer(new AffectationDto.Creation(utilisateur.getId(), organisation.getId(),
                    profilRepository.findByCode(codeProfil).getId()), auteur);
        }
    }

    public void retirer(Utilisateur utilisateur, Organisation organisation, String codeProfil, AuteurInfo auteur) {
        for (Affectation a : repository.findByUtilisateurIdAndActiveTrue(utilisateur.getId())) {
            if (a.getOrganisation().getId().equals(organisation.getId())
                    && a.getProfil().getCode().equals(codeProfil)) {
                revoquer(a.getId(), auteur);
            }
        }
    }

    public AffectationDto.Vue revoquer(UUID id, AuteurInfo auteur) {
        Affectation a = repository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Affectation introuvable : " + id));
        if (!Boolean.TRUE.equals(a.getActive())) {
            return vue(a);
        }
        if (Profil.RESPONSABLE_PROCEDURE.equals(a.getProfil().getCode())) {
            procedures.findByResponsableId(a.getUtilisateur().getId()).stream()
                    .filter(p -> relever(p.getOrganisation(), a.getOrganisation().getId()))
                    .findFirst().ifPresent(p -> {
                        throw new ConflitException("Cette personne est encore manager de « " + p.getLibelle()
                                + " ». Nommez d'abord un autre manager pour cette procédure.");
                    });
        }
        if (Profil.INTERVENANT.equals(a.getProfil().getCode())) {
            // Sans ce rôle, l'agent resterait affiché sur l'opération sans pouvoir la traiter
            intervenants.findFirstByUtilisateurIdAndOperationProcedureVersionProcedureOrganisationId(
                    a.getUtilisateur().getId(), a.getOrganisation().getId()).ifPresent(i -> {
                throw new ConflitException("Cet agent est encore associé à l'opération « " + i.getOperation().getLibelle()
                        + " » (" + i.getOperation().getProcedureVersion().getProcedure().getLibelle()
                        + "). Le manager doit d'abord l'en retirer.");
            });
        }
        a.setActive(false);
        a.setDateModification(Instant.now());
        Affectation saved = repository.save(a);
        auditService.enregistrerSucces(ENTITE, saved.getId(), "REVOCATION", null,
                AuditService.jsonObjet("utilisateurId", a.getUtilisateur().getId().toString(),
                        "organisationId", a.getOrganisation().getId().toString(),
                        "profilCode", a.getProfil().getCode()),
                auteur);
        return vue(saved);
    }

    /** L'organisation est celle donnée, ou l'un de ses services rattachés. */
    private static boolean relever(Organisation organisation, UUID ancetre) {
        java.util.Set<UUID> vues = new java.util.HashSet<>();
        for (Organisation o = organisation; o != null && vues.add(o.getId()); o = o.getParent()) {
            if (o.getId().equals(ancetre)) return true;
        }
        return false;
    }

    @Transactional(readOnly = true)
    public List<AffectationDto.Vue> listerParUtilisateur(UUID utilisateurId) {
        return repository.findByUtilisateurId(utilisateurId).stream().map(this::vue).toList();
    }

    @Transactional(readOnly = true)
    public List<AffectationDto.Vue> listerParOrganisation(UUID organisationId) {
        return repository.findByOrganisationId(organisationId).stream().map(this::vue).toList();
    }

    private AffectationDto.Vue vue(Affectation a) {
        return new AffectationDto.Vue(
                a.getId(),
                a.getUtilisateur().getId(),
                a.getUtilisateur().getNom(),
                a.getOrganisation().getId(),
                a.getOrganisation().getNom(),
                a.getProfil().getId(),
                a.getProfil().getCode(),
                a.getProfil().getNom(),
                Boolean.TRUE.equals(a.getActive()),
                a.getDateCreation());
    }
}
