package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dto.ProcedurePublicationDto;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.StatutProcedure;
import bf.gov.dgsi.demat.procedure.StatutVersion;
import bf.gov.dgsi.demat.procedure.repo.ChampRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureVersionRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * Publication d'une version de procédure (cas complet 0.4).
 *
 * Règle transactionnelle : la version passe EN_VIGUEUR + reçoit sa date de publication,
 * la procédure passe PUBLIEE + active=true, les autres versions EN_VIGUEUR de la même
 * procédure passent REMPLACEE, et une entrée d'audit est écrite. Le tout en une seule
 * transaction.
 *
 * Refus :
 *  - version inconnue → 404
 *  - version pas BROUILLON → 409 (déjà publiée ou remplacée)
 *  - aucune opération active dans la version → 409 (rien à publier)
 */
@Service
public class ProcedurePublicationService {

    static final String ENTITE = "PROCEDURE_VERSION";

    private final ProcedureRepository procedureRepository;
    private final ProcedureVersionRepository versionRepository;
    private final OperationRepository operationRepository;
    private final AuditService auditService;
    private final ChampRepository champRepository;
    private final ModeleActeService modelesActe;

    public ProcedurePublicationService(ProcedureRepository procedureRepository,
                                       ProcedureVersionRepository versionRepository,
                                       OperationRepository operationRepository,
                                       AuditService auditService,
                                       ChampRepository champRepository,
                                       ModeleActeService modelesActe) {
        this.modelesActe = modelesActe;
        this.champRepository = champRepository;
        this.procedureRepository = procedureRepository;
        this.versionRepository = versionRepository;
        this.operationRepository = operationRepository;
        this.auditService = auditService;
    }

    @Transactional
    @CacheEvict(cacheNames = {"procedures", "procedureVersions", "operationsByVersion", "champsByOperation"},
            allEntries = true)
    public ProcedurePublicationDto publier(String codeProcedure, int numero, AuteurInfo auteur) {
        Procedure p = trouverProcedure(codeProcedure);
        ProcedureVersion v = trouverVersion(p, numero);

        if (v.getStatut() != StatutVersion.BROUILLON) {
            throw new ConflitException("La version " + numero + " est " + v.getStatut()
                    + " : seule une version BROUILLON peut être publiée.");
        }

        List<Operation> operations = operationRepository.findByProcedureVersionOrderByOrdre(v);
        boolean auMoinsUneActive = operations.stream()
                .anyMatch(o -> Boolean.TRUE.equals(o.getActive()));
        if (!auMoinsUneActive) {
            throw new ConflitException("La version " + numero
                    + " n'a aucune opération active : impossible de la publier.");
        }

        boolean auMoinsUnChamp = operations.stream()
                .anyMatch(o -> !champRepository.findByOperationOrderByOrdre(o).isEmpty());
        if (!auMoinsUnChamp) {
            throw new ConflitException("La version " + numero
                    + " n'a aucun champ : impossible de la publier.");
        }
        modelesActe.exigerModelePret(p);
        Instant now = Instant.now();
        LocalDate aujourdhui = LocalDate.now();
        String auteurNom = nomAuteur(auteur);

        // Remplacer les autres versions EN_VIGUEUR de la même procédure
        for (ProcedureVersion autre : versionRepository.findByProcedureOrderByVersionNumero(p)) {
            if (!autre.getVersionNumero().equals(numero)
                    && autre.getStatut() == StatutVersion.EN_VIGUEUR) {
                autre.setStatut(StatutVersion.REMPLACEE);
                if (autre.getDateDebutValidite() == null || !aujourdhui.isBefore(autre.getDateDebutValidite())) {
                    autre.setDateFinValidite(aujourdhui);
                }
                autre.setDateModification(now);
                autre.setModifiePar(auteurNom);
                versionRepository.save(autre);
                auditService.enregistrerSucces(ENTITE, autre.getId(), "REMPLACEMENT",
                        AuditService.jsonObjet("statut", StatutVersion.EN_VIGUEUR.name()),
                        AuditService.jsonObjet("statut", StatutVersion.REMPLACEE.name(),
                                "raison", "Publication de la version " + numero),
                        auteur);
            }
        }

        // Publier la version
        v.setStatut(StatutVersion.EN_VIGUEUR);
        v.setDatePublication(now);
        v.setDateDebutValidite(aujourdhui);
        v.setDateModification(now);
        v.setModifiePar(auteurNom);
        versionRepository.save(v);

        // Publier la procédure
        p.setStatut(StatutProcedure.PUBLIEE);
        p.setActive(true);
        p.setDateModification(now);
        p.setModifiePar(auteurNom);
        procedureRepository.save(p);

        auditService.enregistrerSucces(ENTITE, v.getId(), "PUBLICATION",
                AuditService.jsonObjet("statut", StatutVersion.BROUILLON.name(),
                        "procedureStatut", StatutProcedure.BROUILLON.name()),
                AuditService.jsonObjet("statut", StatutVersion.EN_VIGUEUR.name(),
                        "procedureStatut", StatutProcedure.PUBLIEE.name(),
                        "datePublication", now.toString()),
                auteur);

        return new ProcedurePublicationDto(p.getCode(), numero, v.getStatut().name(), now);
    }

    // ------------------------------------------------------------------

    private Procedure trouverProcedure(String code) {
        String c = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        if (c.isEmpty()) {
            throw new IllegalArgumentException("Le code de la procédure est obligatoire.");
        }
        Procedure p = procedureRepository.findByCode(c);
        if (p == null) {
            throw new RessourceIntrouvableException("Procédure '" + c + "' introuvable.");
        }
        return p;
    }

    private ProcedureVersion trouverVersion(Procedure p, int numero) {
        ProcedureVersion v = versionRepository.findByProcedureAndVersionNumero(p, numero);
        if (v == null) {
            throw new RessourceIntrouvableException(
                    "Version " + numero + " introuvable pour la procédure '" + p.getCode() + "'.");
        }
        return v;
    }

    private static String nomAuteur(AuteurInfo auteur) {
        if (auteur == null) return null;
        String nom = auteur.nom() != null ? auteur.nom() : auteur.id();
        return nom != null && nom.length() > 100 ? nom.substring(0, 100) : nom;
    }
}
