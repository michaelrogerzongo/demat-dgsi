package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.organisation.Profil;
import bf.gov.dgsi.demat.utilisateur.AffectationService;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.repo.HistoriqueOperationRepository;
import bf.gov.dgsi.demat.dto.OperationIntervenantAdminDto.*;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.OperationIntervenant;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.repo.OperationIntervenantRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureVersionRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Intervenants d'une opération (cas complet 0.3) : M2M entre Operation et Utilisateur.
 * Qui traite une opération ne dépend pas de la version (rapport 7.5) : l'affectation reste possible après
 * publication et vaut pour la même opération dans toutes les versions, dossiers en cours compris.
 */
@Service
public class OperationIntervenantService {

    static final String ENTITE = "OPERATION_INTERVENANT";

    private final ProcedureRepository procedureRepository;
    private final ProcedureVersionRepository versionRepository;
    private final OperationRepository operationRepository;
    private final OperationIntervenantRepository intervenantRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final HistoriqueOperationRepository historiqueRepository;
    private final AuditService auditService;

    private final AffectationService affectations;

    public OperationIntervenantService(ProcedureRepository procedureRepository,
                                       ProcedureVersionRepository versionRepository,
                                       OperationRepository operationRepository,
                                       OperationIntervenantRepository intervenantRepository,
                                       UtilisateurRepository utilisateurRepository,
                                       HistoriqueOperationRepository historiqueRepository,
                                       AuditService auditService,
            AffectationService affectations) {
        this.affectations = affectations;
        this.procedureRepository = procedureRepository;
        this.versionRepository = versionRepository;
        this.operationRepository = operationRepository;
        this.intervenantRepository = intervenantRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.historiqueRepository = historiqueRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<Vue> lister(String codeProcedure, int numero, UUID operationId) {
        Operation op = operation(codeProcedure, numero, operationId);
        return intervenantRepository.findByOperationId(op.getId()).stream()
                .map(OperationIntervenantService::vue)
                .toList();
    }

    /** Remplace l'ensemble des intervenants de l'opération. Dédoublonne à l'entrée. */
    @Transactional
    public List<Vue> remplacer(String codeProcedure, int numero, UUID operationId,
                               Remplacement demande, AuteurInfo auteur) {
        if (demande == null) {
            throw new IllegalArgumentException("La demande est obligatoire.");
        }
        Operation op = operation(codeProcedure, numero, operationId);
        Set<UUID> cibles = new LinkedHashSet<>();
        if (demande.utilisateurIds() != null) {
            for (UUID id : demande.utilisateurIds()) {
                if (id != null) cibles.add(id);
            }
        }

        List<OperationIntervenant> existants = intervenantRepository.findByOperationId(op.getId());
        List<String> avant = existants.stream()
                .map(i -> String.valueOf(i.getUtilisateur().getId()))
                .sorted()
                .toList();

        Set<UUID> dejaLa = new HashSet<>();
        for (OperationIntervenant i : existants) dejaLa.add(i.getUtilisateur().getId());

        // Validations : tous les utilisateurs ciblés doivent exister.
        List<Utilisateur> utilisateurs = new ArrayList<>();
        for (UUID uid : cibles) {
            Utilisateur u = utilisateurRepository.findById(uid).orElse(null);
            if (u == null) {
                throw new RessourceIntrouvableException("Utilisateur introuvable : " + uid + ".");
            }
            if (dejaLa.contains(uid) && !Boolean.TRUE.equals(u.getActif())) { // déjà là, compte désactivé depuis : on le garde tel quel
                utilisateurs.add(u);
                continue;
            }
            affectations.donnerSiAbsent(u, op.getProcedureVersion().getProcedure().getOrganisation(),
                    Profil.INTERVENANT, auteur);
            utilisateurs.add(u);
        }

        List<Operation> memes = memeOperation(op);
        refuserRetraitAvecDossierEnMain(memes, cibles);

        // Replace : suppression + recréation (audit capture les 2 états).
        List<OperationIntervenant> nouvelles = new ArrayList<>();
        for (Operation o : memes) {
            intervenantRepository.deleteByOperationId(o.getId());
            intervenantRepository.flush();
            for (Utilisateur u : utilisateurs) {
                OperationIntervenant oi = new OperationIntervenant();
                oi.setOperation(o);
                oi.setUtilisateur(u);
                OperationIntervenant enregistre = intervenantRepository.save(oi);
                if (o == op) nouvelles.add(enregistre);
            }
        }

        List<String> apres = nouvelles.stream()
                .map(i -> String.valueOf(i.getUtilisateur().getId()))
                .sorted()
                .toList();

        auditService.enregistrerSucces(ENTITE, op.getId(), "REMPLACEMENT",
                AuditService.jsonObjet("utilisateurIds", String.join(",", avant)),
                AuditService.jsonObjet("utilisateurIds", String.join(",", apres)),
                auteur);

        return nouvelles.stream().map(OperationIntervenantService::vue).toList();
    }

    // ------------------------------------------------------------------

    /** L'opération et ses équivalentes (même code) dans les autres versions de la procédure. */
    private List<Operation> memeOperation(Operation op) {
        List<Operation> resultat = new ArrayList<>(List.of(op));
        for (ProcedureVersion v : versionRepository.findByProcedureOrderByVersionNumero(
                op.getProcedureVersion().getProcedure())) {
            if (v.getId().equals(op.getProcedureVersion().getId())) continue;
            Operation autre = operationRepository.findByProcedureVersionAndCode(v, op.getCode());
            if (autre != null) resultat.add(autre);
        }
        return resultat;
    }

    /** Un dossier pris en charge ne peut être décidé que par son agent : le retirer le bloquerait. */
    private void refuserRetraitAvecDossierEnMain(List<Operation> operations, Set<UUID> gardes) {
        Set<String> retires = new HashSet<>();
        for (Operation o : operations) {
            for (OperationIntervenant i : intervenantRepository.findByOperationId(o.getId())) {
                UUID id = i.getUtilisateur().getId();
                if (!gardes.contains(id)) retires.add(id.toString());
            }
        }
        if (retires.isEmpty()) return;
        List<HistoriqueOperation> enMain = historiqueRepository
                .findByOperationIdInAndPrisEnChargeParIdInAndCouranteTrueAndDecisionIsNull(
                        operations.stream().map(Operation::getId).toList(), retires);
        if (!enMain.isEmpty()) {
            HistoriqueOperation h = enMain.get(0);
            throw new ConflitException("Impossible de retirer cet agent : le dossier "
                    + h.getDossier().getReference() + " est en cours de traitement à son nom. Il doit d'abord le terminer.");
        }
    }

    private Operation operation(String codeProcedure, int numero, UUID operationId) {
        Procedure p = procedure(codeProcedure);
        ProcedureVersion v = version(p, numero);
        Operation op = operationRepository.findById(operationId).orElse(null);
        if (op == null || op.getProcedureVersion() == null
                || !v.getId().equals(op.getProcedureVersion().getId())) {
            throw new RessourceIntrouvableException("Opération introuvable dans cette version.");
        }
        return op;
    }

    private Procedure procedure(String code) {
        String c = exigerTexte(code, "Le code de la procédure est obligatoire.").toUpperCase(Locale.ROOT);
        Procedure p = procedureRepository.findByCode(c);
        if (p == null) {
            throw new RessourceIntrouvableException("Procédure '" + c + "' introuvable.");
        }
        return p;
    }

    private ProcedureVersion version(Procedure p, int numero) {
        ProcedureVersion v = versionRepository.findByProcedureAndVersionNumero(p, numero);
        if (v == null) {
            throw new RessourceIntrouvableException(
                    "Version " + numero + " introuvable pour la procédure '" + p.getCode() + "'.");
        }
        return v;
    }

    private static Vue vue(OperationIntervenant i) {
        Utilisateur u = i.getUtilisateur();
        return new Vue(i.getId(),
                u == null ? null : u.getId(),
                u == null ? null : u.getNom());
    }

    private static String exigerTexte(String valeur, String message) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return valeur.trim();
    }
}
