package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.repo.HistoriqueOperationRepository;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.RegleEscalade;
import bf.gov.dgsi.demat.procedure.repo.RegleEscaladeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Escalade des opérations en retard (cas complet 0.2 / 2.x).
 *
 * Deux comportements cohabitent :
 *
 *  - <b>Sans règle</b> (operation.regle_escalade_id == null, ou règle désactivée) :
 *    comportement historique — escalade dès que l'échéance est dépassée, priorité 1,
 *    destinataire = agent en charge (fallback instructeur). Préservé pour rétrocompatibilité.
 *
 *  - <b>Avec règle active</b> : n'escalade que lorsque {@code echeance + delai_jours <= now}.
 *    La règle porte l'action (ALERTE / ESCALADE / NOTIFICATION) et le type de destinataire
 *    (RESPONSABLE_PROCEDURE / ADMIN_ORGANISATION / SUPER_ADMIN), passés à
 *    {@link NotificationEmissionService#notifierEscalade(bf.gov.dgsi.demat.dossier.Dossier,
 *    HistoriqueOperation, RegleEscalade)}.
 *
 * Les lignes non encore dues (règle avec délai non écoulé) ne sont PAS marquées : elles
 * reviendront au prochain tick jusqu'à ce que le délai soit écoulé. C'est acceptable pour
 * les volumétries actuelles ; optimisation possible en liant regleEscaladeId par une
 * @ManyToOne JPA pour filtrer côté requête (Phase ultérieure).
 */
@Service
@Transactional
public class EscaladeService {

    private static final Logger log = LoggerFactory.getLogger(EscaladeService.class);

    private final HistoriqueOperationRepository historiqueRepository;
    private final NotificationEmissionService notificationService;
    private final RegleEscaladeRepository regleEscaladeRepository;

    public EscaladeService(HistoriqueOperationRepository historiqueRepository,
                           NotificationEmissionService notificationService,
                           RegleEscaladeRepository regleEscaladeRepository) {
        this.historiqueRepository = historiqueRepository;
        this.notificationService = notificationService;
        this.regleEscaladeRepository = regleEscaladeRepository;
    }

    /**
     * Parcourt les opérations en retard non encore escaladées et crée une notification
     * pour chacune, selon la règle d'escalade liée le cas échéant.
     * Retourne le nombre de notifications créées. Idempotent : une ligne escaladée
     * est marquée et n'est plus traitée.
     */
    public int declencher() {
        Instant maintenant = Instant.now();
        List<HistoriqueOperation> enRetard =
                historiqueRepository.findEnRetardNonEscaladees(maintenant);
        int count = 0;
        for (HistoriqueOperation h : enRetard) {
            RegleEscalade regle = chargerRegleActive(h);
            if (regle != null && !delaiEcoule(h, regle, maintenant)) {
                // Règle avec délai non encore écoulé : on retentera au prochain tick.
                continue;
            }
            try {
                var notif = notificationService.notifierEscalade(h.getDossier(), h, regle);
                if (notif != null) {
                    count++;
                } else {
                    log.warn("Escalade : aucun destinataire pour le dossier {} (op {})",
                            h.getDossier().getReference(),
                            h.getOperation() == null ? "?" : h.getOperation().getCode());
                }
                h.setEscaladeEnvoyeeLe(maintenant);
                historiqueRepository.save(h);
            } catch (Exception e) {
                log.error("Escalade : erreur sur la ligne {} : {}", h.getId(), e.getMessage());
            }
        }
        if (count > 0) {
            log.info("Escalade : {} notification(s) creee(s) sur {} ligne(s) en retard",
                    count, enRetard.size());
        }
        return count;
    }

    /** Règle active liée à l'opération, ou null si aucune / si désactivée. */
    private RegleEscalade chargerRegleActive(HistoriqueOperation h) {
        Operation op = h.getOperation();
        if (op == null || op.getRegleEscaladeId() == null) {
            return null;
        }
        RegleEscalade r = regleEscaladeRepository.findById(op.getRegleEscaladeId()).orElse(null);
        if (r == null || Boolean.FALSE.equals(r.getActive())) {
            return null;
        }
        return r;
    }

    private static boolean delaiEcoule(HistoriqueOperation h, RegleEscalade r, Instant maintenant) {
        if (h.getEcheance() == null || r.getDelaiDeclenchementJours() == null) {
            return true; // pas de délai exploitable : escalade immédiate
        }
        Instant due = h.getEcheance().plus(r.getDelaiDeclenchementJours(), ChronoUnit.DAYS);
        return !due.isAfter(maintenant);
    }
}
