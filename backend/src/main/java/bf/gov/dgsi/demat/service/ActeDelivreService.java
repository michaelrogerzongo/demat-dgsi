package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.security.HabilitationService;
import bf.gov.dgsi.demat.acte.ActeDelivre;
import bf.gov.dgsi.demat.acte.StatutActe;
import bf.gov.dgsi.demat.acte.repo.ActeDelivreRepository;
import bf.gov.dgsi.demat.dto.ActeADelivrerDto;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.Year;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class ActeDelivreService {
    private static final String ENTITE_ACTE = "ACTE";
    private static final String AGENT = "AGENT";
    private static final int MAX_MOTIF = 2000;

    private final ActeDelivreRepository acteRepository;
    private final DossierRepository dossierRepository;
    private final AuditService auditService;

    private final HabilitationService habilitation;
    private final ModeleActeService modeles;
    private final NotificationEmissionService notifications;

    public ActeDelivreService(ActeDelivreRepository acteRepository, DossierRepository dossierRepository, AuditService auditService,
            HabilitationService habilitation, ModeleActeService modeles, NotificationEmissionService notifications) {
        this.modeles = modeles;
        this.notifications = notifications;
        this.habilitation = habilitation;
        this.acteRepository = acteRepository;
        this.dossierRepository = dossierRepository;
        this.auditService = auditService;
    }

    /** Le manager délivre l'acte d'un dossier accepté. */
    public ActeDelivre delivrer(UUID dossierId, Instant dateExpiration, AuteurInfo auteur) {
        exigerAgent(auteur);
        exiger(dossierId != null, "L'identifiant du dossier est obligatoire.");
        exiger(dateExpiration == null || dateExpiration.isAfter(Instant.now()), "La date d'expiration doit être dans le futur.");
        Dossier dossier = dossierRepository.findById(dossierId).orElseThrow(() -> new IllegalArgumentException("Dossier introuvable : " + dossierId));
        habilitation.exigerResponsable(dossier, auteur.id());
        if (!HabilitationService.documentPrevu(dossier)) throw new IllegalStateException("Cette procédure ne délivre pas de document.");
        if (dossier.getStatut() != StatutDossier.ACCEPTE) throw new IllegalStateException("Délivrance impossible : le dossier est au statut " + dossier.getStatut() + ", attendu ACCEPTE.");
        if (acteRepository.countByDossierIdAndStatut(dossierId, StatutActe.VALIDE) > 0) throw new IllegalStateException("Un acte VALIDE existe déjà pour ce dossier. Annulez-le avant d'en délivrer un nouveau.");
        return creer(dossier, dateExpiration, auteur);
    }

    /**
     * La dernière opération vient d'être validée : l'acte est créé avec cette décision.
     * Sans modèle ni opération de type DELIVRANCE, il attend le manager (« Actes à délivrer »).
     * L'appelant (DecisionService) a déjà vérifié que l'agent est intervenant de cette opération.
     */
    public ActeDelivre delivrerALaFin(Dossier dossier, boolean delivranceValidee, AuteurInfo auteur) {
        exigerAgent(auteur);
        if (!HabilitationService.documentPrevu(dossier)) return null;
        if (!delivranceValidee && !HabilitationService.modelePret(dossier)) return null;
        if (acteRepository.countByDossierIdAndStatut(dossier.getId(), StatutActe.VALIDE) > 0) return null;
        return creer(dossier, null, auteur);
    }

    /** Les dossiers acceptés qui attendent leur acte, pour le manager connecté. */
    @Transactional(readOnly = true)
    public List<ActeADelivrerDto> aDelivrer(String agentId) {
        UUID manager;
        try {
            manager = UUID.fromString(agentId);
        } catch (IllegalArgumentException e) {
            return List.of();
        }
        return dossierRepository.findActesADelivrer(manager).stream()
                .filter(d -> habilitation.droits(d, agentId).delivrer())
                .map(d -> new ActeADelivrerDto(d.getReference(), d.getUsagerNom(),
                        d.getProcedureVersion().getProcedure().getLibelle(),
                        d.getDateCloture() == null ? d.getDateDerniereModification() : d.getDateCloture()))
                .toList();
    }

    private ActeDelivre creer(Dossier dossier, Instant dateExpiration, AuteurInfo auteur) {
        String reference = genererReference();
        ModeleActeService.Contenu contenu = modeles.composer(dossier, auteur, reference);
        String type = dossier.getProcedureVersion().getProcedure().getCode();
        if (type.length() > 50) type = type.substring(0, 50);
        ActeDelivre acte = new ActeDelivre();
        acte.setDossier(dossier);
        acte.setTypeActe(type);
        acte.setLibelle(contenu.titre());
        // Texte et organisation figés : modifier le modèle plus tard ne change pas un acte délivré.
        acte.setContenuJson(AuditService.jsonObjet("texte", contenu.texte(), "organisation", contenu.organisation()));
        acte.setReference(reference);
        if (contenu.pdf() != null) { // modèle Word : le PDF remis est conservé tel quel
            acte.setFichierNom(reference + ".pdf");
            acte.setFichierType("application/pdf");
            acte.setFichierTaille((long) contenu.pdf().length);
            acte.setFichierDonnees(contenu.pdf());
        }
        acte.setDateExpiration(dateExpiration);
        acte.setStatut(StatutActe.VALIDE);
        acte.setAgentDelivreurId(auteur.id());
        acte.setAgentDelivreurNom(contenu.agentNom());
        acte.setCreePar(auteur.id());
        ActeDelivre saved = acteRepository.save(acte);
        auditService.enregistrerSucces(ENTITE_ACTE, saved.getId(), "DELIVRANCE", null,
                AuditService.jsonObjet("reference", saved.getReference(), "typeActe", type, "statut", StatutActe.VALIDE.name()), auteur);
        notifications.notifierActe(dossier, saved);
        return saved;
    }

    public ActeDelivre annuler(UUID acteId, String motif, AuteurInfo auteur) {
        return retirer(acteId, StatutActe.ANNULE, "ANNULATION", motif, auteur);
    }

    public ActeDelivre revoquer(UUID acteId, String motif, AuteurInfo auteur) {
        return retirer(acteId, StatutActe.REVOQUE, "REVOCATION", motif, auteur);
    }

    private ActeDelivre retirer(UUID acteId, StatutActe nouveauStatut, String action, String motif, AuteurInfo auteur) {
        exigerAgent(auteur);
        exiger(acteId != null, "L'identifiant de l'acte est obligatoire.");
        String raison = texteObligatoire(motif, "Le motif", MAX_MOTIF);
        ActeDelivre acte = acteRepository.findById(acteId).orElseThrow(() -> new IllegalArgumentException("Acte introuvable : " + acteId));
        habilitation.exigerResponsable(acte.getDossier(), auteur.id());
        if (acte.getStatut() != StatutActe.VALIDE) throw new IllegalStateException("L'acte est au statut " + acte.getStatut() + " : action impossible.");
        acte.setStatut(nouveauStatut);
        acte.setMotifRevocation(raison);
        acte.setModifiePar(auteur.id());
        ActeDelivre saved = acteRepository.save(acte);
        auditService.enregistrerSucces(ENTITE_ACTE, saved.getId(), action,
                AuditService.jsonObjet("statut", StatutActe.VALIDE.name()),
                AuditService.jsonObjet("statut", nouveauStatut.name(), "motif", raison), auteur);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<ActeDelivre> consulterParDossier(UUID dossierId) { return acteRepository.findByDossierId(dossierId); }

    private String genererReference() {
        String reference;
        do {
            reference = "ACT-" + Year.now(ZoneOffset.UTC).getValue() + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        } while (acteRepository.findByReference(reference) != null);
        return reference;
    }

    private static void exigerAgent(AuteurInfo auteur) {
        exiger(auteur != null && auteur.id() != null && !auteur.id().isBlank(), "L'identifiant de l'auteur est obligatoire.");
        if (!AGENT.equals(auteur.type())) throw new IllegalStateException("Seul un agent peut effectuer cette action.");
    }

    private static String texteObligatoire(String valeur, String nom, int max) {
        exiger(valeur != null && !valeur.isBlank(), nom + " est obligatoire.");
        String propre = valeur.trim();
        exiger(propre.length() <= max, nom + " dépasse " + max + " caractères.");
        return propre;
    }

    private static void exiger(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }
}
