package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.Dossier;
import jakarta.persistence.EntityManager;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class DossierService {

    private static final String ENTITE_DOSSIER = "DOSSIER";
    private static final char[] ALPHABET_CODE_SUIVI = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Map<StatutDossier, Set<StatutDossier>> TRANSITIONS = new EnumMap<>(StatutDossier.class);
    private static final Set<StatutDossier> EXIGENT_COMMENTAIRE = EnumSet.of(StatutDossier.REFUSE, StatutDossier.EN_ATTENTE_COMPLEMENT);
    private static final Set<StatutDossier> EXIGENT_USAGER = EnumSet.of(StatutDossier.SOUMIS, StatutDossier.ANNULE);
    private static final Set<StatutDossier> EXIGENT_AGENT = EnumSet.of(StatutDossier.EN_COURS, StatutDossier.ACCEPTE, StatutDossier.REFUSE, StatutDossier.EN_ATTENTE_COMPLEMENT);

    static {
        TRANSITIONS.put(StatutDossier.BROUILLON, EnumSet.of(StatutDossier.SOUMIS));
        TRANSITIONS.put(StatutDossier.SOUMIS, EnumSet.of(StatutDossier.EN_COURS, StatutDossier.ANNULE));
        TRANSITIONS.put(StatutDossier.EN_COURS, EnumSet.of(StatutDossier.EN_ATTENTE_COMPLEMENT, StatutDossier.ACCEPTE, StatutDossier.REFUSE));
        TRANSITIONS.put(StatutDossier.EN_ATTENTE_COMPLEMENT, EnumSet.of(StatutDossier.EN_COURS, StatutDossier.ANNULE));
        TRANSITIONS.put(StatutDossier.ACCEPTE, EnumSet.noneOf(StatutDossier.class));
        TRANSITIONS.put(StatutDossier.REFUSE, EnumSet.noneOf(StatutDossier.class));
        TRANSITIONS.put(StatutDossier.ANNULE, EnumSet.noneOf(StatutDossier.class));
    }

    private final DossierRepository dossierRepository;
    private final AuditService auditService;
    private final HistoriqueService historiqueService;
    private final EntityManager entityManager;
    private final NotificationEmissionService notificationService;

    public DossierService(DossierRepository dossierRepository, AuditService auditService,
                          HistoriqueService historiqueService, EntityManager entityManager,
                          NotificationEmissionService notificationService) {
        this.dossierRepository = dossierRepository;
        this.auditService = auditService;
        this.historiqueService = historiqueService;
        this.entityManager = entityManager;
        this.notificationService = notificationService;
    }

    public Dossier createDossier(String reference, ProcedureVersion procedureVersion, String usagerId) {
        Dossier dossier = new Dossier();
        dossier.setReference(reference);
        dossier.setProcedureVersion(procedureVersion);
        dossier.setUsagerId(usagerId);
        dossier.setStatut(StatutDossier.BROUILLON);
        Dossier saved = dossierRepository.save(dossier);
        AuteurInfo auteur = AuteurInfo.of(usagerId, "USAGER");
        historiqueService.enregistrerTransition(saved, null, null, StatutDossier.BROUILLON.name(), "Création du dossier", auteur, null);
        auditService.enregistrerSucces(ENTITE_DOSSIER, saved.getId(), "CREATION", null,
                AuditService.jsonObjet("reference", reference, "statut", StatutDossier.BROUILLON.name()), auteur);
        return saved;
    }

    public String genererReferenceDossier() {
        Object n = entityManager.createNativeQuery("SELECT nextval('seq_dossiers_reference')").getSingleResult();
        long numero = ((Number) n).longValue();
        return String.format("D-%04d", numero);
    }

    public static String genererCodeSuivi() {
        StringBuilder sb = new StringBuilder(9);
        for (int i = 0; i < 8; i++) {
            if (i == 4) sb.append('-');
            sb.append(ALPHABET_CODE_SUIVI[RANDOM.nextInt(ALPHABET_CODE_SUIVI.length)]);
        }
        return sb.toString();
    }

    public Dossier creerDossier(ProcedureVersion procedureVersion, String usagerId,
                                 String usagerNom, String usagerEmail, String usagerTelephone) {
        if (procedureVersion == null) throw new IllegalArgumentException("La version de procédure est obligatoire.");
        if (usagerId == null || usagerId.isBlank()) throw new IllegalArgumentException("L'identifiant usager est obligatoire.");
        String reference = genererReferenceDossier();
        Dossier dossier = new Dossier();
        dossier.setReference(reference);
        dossier.setProcedureVersion(procedureVersion);
        dossier.setUsagerId(usagerId);
        dossier.setUsagerNom(usagerNom);
        dossier.setUsagerEmail(usagerEmail);
        dossier.setUsagerTelephone(usagerTelephone);
        dossier.setStatut(StatutDossier.BROUILLON);
        Dossier saved = dossierRepository.save(dossier);
        AuteurInfo auteur = AuteurInfo.of(usagerId, "USAGER");
        historiqueService.enregistrerTransition(saved, null, null, StatutDossier.BROUILLON.name(),
                "Création du dossier", auteur, null);
        auditService.enregistrerSucces(ENTITE_DOSSIER, saved.getId(), "CREATION", null,
                AuditService.jsonObjet("reference", reference, "statut", StatutDossier.BROUILLON.name()), auteur);
        return saved;
    }

    public Dossier findByReference(String reference) { return dossierRepository.findByReference(reference); }

    public Dossier findById(UUID id) { return dossierRepository.findById(id).orElse(null); }

    public List<Dossier> lister(String usagerId, StatutDossier statut, UUID procedureVersionId) {
        List<Dossier> tous = dossierRepository.findAll();
        return tous.stream()
                .filter(d -> usagerId == null || usagerId.equals(d.getUsagerId()))
                .filter(d -> statut == null || statut == d.getStatut())
                .filter(d -> procedureVersionId == null
                        || (d.getProcedureVersion() != null && procedureVersionId.equals(d.getProcedureVersion().getId())))
                .toList();
    }
    public List<Dossier> findByProcedureVersion(ProcedureVersion procedureVersion) { return dossierRepository.findByProcedureVersion(procedureVersion); }
    public List<Dossier> findByUsagerId(String usagerId) { return dossierRepository.findByUsagerId(usagerId); }

    public Dossier transitionnerEtat(Dossier dossier, String nouveauStatut, String auteurId, String auteurType, String commentaire) {
        return transitionnerEtat(dossier, nouveauStatut, commentaire, AuteurInfo.of(auteurId, auteurType));
    }

    public Dossier transitionnerEtat(Dossier dossier, String nouveauStatut, String commentaire, AuteurInfo auteur) {
        return transitionnerEtat(dossier, StatutDossier.depuis(nouveauStatut), commentaire, auteur);
    }

    public Dossier transitionnerEtat(Dossier dossier, StatutDossier nouveauStatut, String commentaire, AuteurInfo auteur) {
        if (dossier == null) throw new IllegalArgumentException("Le dossier est obligatoire.");
        if (nouveauStatut == null) throw new IllegalArgumentException("Le statut cible est obligatoire.");
        if (auteur == null || auteur.id() == null || auteur.id().isBlank()) throw new IllegalArgumentException("L'identifiant de l'auteur est obligatoire.");
        StatutDossier ancienStatut = dossier.getStatut();
        if (ancienStatut == null) throw new IllegalStateException("Le dossier n'a pas de statut courant.");
        Set<StatutDossier> cibles = TRANSITIONS.getOrDefault(ancienStatut, Set.of());
        if (!cibles.contains(nouveauStatut)) throw new IllegalStateException("Transition interdite : " + ancienStatut + " -> " + nouveauStatut);
        exigerRole(auteur, ancienStatut, nouveauStatut);
        if (EXIGENT_COMMENTAIRE.contains(nouveauStatut) && (commentaire == null || commentaire.isBlank()))
            throw new IllegalArgumentException("Un commentaire est obligatoire pour la transition vers " + nouveauStatut + ".");
        historiqueService.enregistrerTransition(dossier, null, ancienStatut.name(), nouveauStatut.name(), commentaire, auteur, null);
        if (ancienStatut == StatutDossier.BROUILLON && nouveauStatut == StatutDossier.SOUMIS) {
            dossier.setDateDepot(Instant.now());
            if (dossier.getCodeSuivi() == null || dossier.getCodeSuivi().isBlank()) {
                dossier.setCodeSuivi(genererCodeSuivi());
            }
        }
        if (nouveauStatut == StatutDossier.EN_COURS && ancienStatut == StatutDossier.SOUMIS) {
            dossier.setAgentInstructeurId(auteur.id());
            dossier.setAgentInstructeurNom(auteur.nom());
        }
        if (nouveauStatut == StatutDossier.REFUSE) dossier.setMotifRejet(commentaire);
        if (nouveauStatut == StatutDossier.ACCEPTE || nouveauStatut == StatutDossier.REFUSE || nouveauStatut == StatutDossier.ANNULE) dossier.setDateCloture(Instant.now());
        dossier.setStatut(nouveauStatut);
        dossier.setDateDerniereModification(Instant.now());
        String ancienneValeur = AuditService.jsonObjet("statut", ancienStatut.name());
        String nouvelleValeur = (commentaire == null || commentaire.isBlank())
                ? AuditService.jsonObjet("statut", nouveauStatut.name())
                : AuditService.jsonObjet("statut", nouveauStatut.name(), "commentaire", commentaire.trim());
        auditService.enregistrerSucces(ENTITE_DOSSIER, dossier.getId(), "TRANSITION_ETAT", ancienneValeur, nouvelleValeur, auteur);
        notificationService.notifierTransition(dossier, ancienStatut, nouveauStatut, commentaire);
        return dossierRepository.save(dossier);
    }

    private static void exigerRole(AuteurInfo auteur, StatutDossier ancienStatut, StatutDossier cible) {
        String type = auteur.type();
        if (EXIGENT_USAGER.contains(cible) && !"USAGER".equals(type))
            throw new IllegalStateException("Transition vers " + cible + " réservée à l'usager.");
        boolean retourComplement = cible == StatutDossier.EN_COURS && ancienStatut == StatutDossier.EN_ATTENTE_COMPLEMENT;
        if (EXIGENT_AGENT.contains(cible) && !retourComplement && !"AGENT".equals(type))
            throw new IllegalStateException("Transition vers " + cible + " réservée à un agent.");
    }
}
