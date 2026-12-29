package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.acte.ActeDelivre;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.RegleEscalade;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.notification.Notification;
import bf.gov.dgsi.demat.notification.repo.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@Transactional
public class NotificationEmissionService {

    private static final String TYPE = "STATUT_DOSSIER";
    private static final String CANAL = "EMAIL";
    private static final String STATUT_INITIAL = "EN_ATTENTE";

    private static final DateTimeFormatter FORMAT_ECHEANCE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm").withZone(ZoneOffset.UTC);

    private final NotificationRepository repository;

    public NotificationEmissionService(NotificationRepository repository) {
        this.repository = repository;
    }

    /**
     * Cree une notification en base pour le citoyen, a chaque changement de statut.
     * Appelee par DossierService.transitionnerEtat (point unique).
     * No-op si pas d'email ou pas d'usagerId.
     */
    public Notification notifierTransition(Dossier dossier, StatutDossier ancien,
                                            StatutDossier nouveau, String commentaire) {
        if (dossier == null) throw new IllegalArgumentException("Le dossier est obligatoire.");
        if (nouveau == null) throw new IllegalArgumentException("Le nouveau statut est obligatoire.");
        if (dossier.getUsagerEmail() == null || dossier.getUsagerEmail().isBlank()) return null;
        if (dossier.getUsagerId() == null || dossier.getUsagerId().isBlank()) return null;

        Notification n = new Notification();
        n.setDestinataireId(dossier.getUsagerId());
        n.setDestinataireEmail(dossier.getUsagerEmail());
        n.setTypeNotification(TYPE);
        n.setCanal(CANAL);
        n.setSujet(composerSujet(dossier));
        n.setCorps(composerCorps(dossier, ancien, nouveau, commentaire));
        n.setPriorite(0);
        n.setStatut(STATUT_INITIAL);
        n.setMetadonneesJson(AuditService.jsonObjet(
                "dossierId", dossier.getId() == null ? null : dossier.getId().toString(),
                "reference", dossier.getReference(),
                "codeSuivi", dossier.getCodeSuivi(),
                "ancienStatut", ancien == null ? null : ancien.name(),
                "nouveauStatut", nouveau.name()));
        return repository.save(n);
    }

    /**
     * Cree une notification d'escalade pour une operation en retard.
     * Destinataire : l'agent en charge (prisEnChargeParId), sinon l'agent instructeur du dossier.
     * Retourne null si aucun destinataire n'est identifiable (pas de notification).
     */
    public Notification notifierEscalade(Dossier dossier, HistoriqueOperation ligne, RegleEscalade regle) {
        if (dossier == null) throw new IllegalArgumentException("Le dossier est obligatoire.");
        if (ligne == null) throw new IllegalArgumentException("La ligne d'historique est obligatoire.");

        // Résolution du destinataire (Phase 3c-3) : la règle RESPONSABLE_PROCEDURE
        // est résolue via procedures.responsable_id. Les autres types retombent
        // sur le comportement historique (agent en charge puis instructeur).
        String destinataireId = null;
        String destinataireEmail = null;
        String destinataireNom = null;
        if (regle != null && regle.getDestinataire() != null
                && regle.getDestinataire() == RegleEscalade.DestinataireEscalade.RESPONSABLE_PROCEDURE) {
            Utilisateur resp = resolveResponsableProcedure(dossier);
            if (resp != null) {
                destinataireId = resp.getId() == null ? null : resp.getId().toString();
                destinataireEmail = resp.getEmail();
                destinataireNom = resp.getNom();
            }
        }
        if (destinataireId == null || destinataireId.isBlank()) {
            destinataireId = ligne.getPrisEnChargeParId();
            if (destinataireId == null || destinataireId.isBlank()) {
                destinataireId = dossier.getAgentInstructeurId();
            }
            if (destinataireId == null || destinataireId.isBlank()) {
                return null;
            }
            destinataireEmail = dossier.getUsagerEmail(); // comportement historique
        }

        Operation op = ligne.getOperation();
        String codeOp = op == null ? "(opération)" : op.getCode();
        String libelleOp = op == null ? "" : op.getLibelle();

        Notification n = new Notification();
        n.setDestinataireId(destinataireId);
        n.setDestinataireEmail(destinataireEmail);
        n.setTypeNotification("ESCALADE_OPERATION");
        n.setCanal("EMAIL");
        n.setSujet("Retard sur le dossier " + dossier.getReference());
        n.setCorps(String.format(
                "Le dossier %s est en retard sur l'opération %s%s. Échéance dépassée depuis le %s.",
                dossier.getReference(),
                codeOp,
                libelleOp.isEmpty() ? "" : " (" + libelleOp + ")",
                ligne.getEcheance() == null ? "?" : FORMAT_ECHEANCE.format(ligne.getEcheance())));
        int priorite = 1;
        String actionCode = null;
        String destType = null;
        if (regle != null) {
            priorite = switch (regle.getAction()) {
                case NOTIFICATION -> 0;
                case ALERTE -> 1;
                case ESCALADE -> 2;
            };
            actionCode = regle.getAction().name();
            destType = regle.getDestinataire().name();
        }
        n.setPriorite(priorite);
        n.setStatut(STATUT_INITIAL);
        n.setMetadonneesJson(AuditService.jsonObjet(
                "dossierId", dossier.getId() == null ? null : dossier.getId().toString(),
                "reference", dossier.getReference(),
                "operationCode", codeOp,
                "echeance", ligne.getEcheance() == null ? null : ligne.getEcheance().toString(),
                "escalade", "true",
                "regleId", regle == null || regle.getId() == null ? null : regle.getId().toString(),
                "regleNom", regle == null ? null : regle.getNom(),
                "action", actionCode,
                "destinataireType", destType,
                "destinataireNom", destinataireNom));
        return repository.save(n);
    }

    /** Prévient le citoyen que son document est prêt. Sans e-mail, pas de notification. */
    public Notification notifierActe(Dossier dossier, ActeDelivre acte) {
        if (dossier.getUsagerEmail() == null || dossier.getUsagerEmail().isBlank()) return null;
        if (dossier.getUsagerId() == null || dossier.getUsagerId().isBlank()) return null;
        Notification n = new Notification();
        n.setDestinataireId(dossier.getUsagerId());
        n.setDestinataireEmail(dossier.getUsagerEmail());
        n.setTypeNotification("ACTE_DELIVRE");
        n.setCanal(CANAL);
        n.setSujet("Votre document est prêt : dossier " + dossier.getReference());
        n.setCorps(String.format("Votre document \u00ab %s \u00bb est prêt (référence %s). "
                        + "Connectez-vous et ouvrez le dossier %s pour le télécharger.",
                acte.getLibelle(), acte.getReference(), dossier.getReference()));
        n.setPriorite(0);
        n.setStatut(STATUT_INITIAL);
        n.setMetadonneesJson(AuditService.jsonObjet(
                "dossierId", dossier.getId() == null ? null : dossier.getId().toString(),
                "reference", dossier.getReference(),
                "acteReference", acte.getReference()));
        return repository.save(n);
    }

    public List<Notification> listerParDestinataire(String destinataireId) {
        return repository.findByDestinataireId(destinataireId);
    }

    public List<Notification> listerEnAttente() {
        return repository.findByStatut(STATUT_INITIAL);
    }

    private static String composerSujet(Dossier d) {
        String ref = d.getReference() == null ? "" : " " + d.getReference();
        return "Mise à jour de votre dossier" + ref;
    }

    private static String composerCorps(Dossier d, StatutDossier ancien,
                                         StatutDossier nouveau, String commentaire) {
        String ref = d.getReference() == null ? "" : d.getReference();
        return switch (nouveau) {
            case SOUMIS -> String.format(
                    "Votre demande %s a été reçue. Code de suivi : %s",
                    ref, d.getCodeSuivi() == null ? "(non disponible)" : d.getCodeSuivi());
            case EN_COURS -> ancien == StatutDossier.EN_ATTENTE_COMPLEMENT
                    ? String.format("Votre complément pour le dossier %s a bien été reçu.", ref)
                    : String.format("Votre dossier %s est en cours de traitement.", ref);
            case EN_ATTENTE_COMPLEMENT -> String.format(
                    "Votre dossier %s est en attente de complément.%s",
                    ref,
                    (commentaire == null || commentaire.isBlank())
                            ? ""
                            : " Message : " + commentaire.trim());
            case ACCEPTE -> String.format("Votre demande %s a été acceptée.", ref);
            case REFUSE -> String.format(
                    "Votre demande %s a été refusée.%s",
                    ref,
                    (commentaire == null || commentaire.isBlank())
                            ? ""
                            : " Motif : " + commentaire.trim());
            case ANNULE -> String.format("Votre demande %s a été retirée.", ref);
            default -> String.format(
                    "Le statut de votre dossier %s est maintenant : %s.", ref, nouveau);
        };
    }

    /**
     * Résout le responsable de la procédure liée au dossier (Phase 3c-3).
     * Chaîne : dossier → procedureVersion → procedure → responsable.
     * Retourne null si la chaîne est incomplète (pas de responsable défini).
     */
    private static Utilisateur resolveResponsableProcedure(Dossier dossier) {
        if (dossier == null) return null;
        var pv = dossier.getProcedureVersion();
        if (pv == null) return null;
        var proc = pv.getProcedure();
        if (proc == null) return null;
        return proc.getResponsable();
    }

}
