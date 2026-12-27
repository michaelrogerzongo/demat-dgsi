package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.document.TypeDocument;
import bf.gov.dgsi.demat.document.repo.TypeDocumentRepository;
import bf.gov.dgsi.demat.dossier.repo.DossierVersionUsageRepository;
import bf.gov.dgsi.demat.dto.OperationDocumentExigeAdminDto.*;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.OperationDocumentExige;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.StatutVersion;
import bf.gov.dgsi.demat.procedure.repo.OperationDocumentExigeRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureVersionRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Documents exigés par une opération (cas complet 0.3) : M2M entre Operation et TypeDocument.
 * Même règle de verrouillage que l'éditeur de contenu.
 */
@Service
public class OperationDocumentExigeService {

    static final String ENTITE = "OPERATION_DOCUMENT_EXIGE";

    private final ProcedureRepository procedureRepository;
    private final ProcedureVersionRepository versionRepository;
    private final OperationRepository operationRepository;
    private final OperationDocumentExigeRepository documentExigeRepository;
    private final TypeDocumentRepository typeDocumentRepository;
    private final DossierVersionUsageRepository usageRepository;
    private final AuditService auditService;

    public OperationDocumentExigeService(ProcedureRepository procedureRepository,
                                         ProcedureVersionRepository versionRepository,
                                         OperationRepository operationRepository,
                                         OperationDocumentExigeRepository documentExigeRepository,
                                         TypeDocumentRepository typeDocumentRepository,
                                         DossierVersionUsageRepository usageRepository,
                                         AuditService auditService) {
        this.procedureRepository = procedureRepository;
        this.versionRepository = versionRepository;
        this.operationRepository = operationRepository;
        this.documentExigeRepository = documentExigeRepository;
        this.typeDocumentRepository = typeDocumentRepository;
        this.usageRepository = usageRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<Vue> lister(String codeProcedure, int numero, UUID operationId) {
        Operation op = operation(codeProcedure, numero, operationId, false);
        return documentExigeRepository.findByOperationId(op.getId()).stream()
                .map(OperationDocumentExigeService::vue)
                .toList();
    }

    @Transactional
    public List<Vue> remplacer(String codeProcedure, int numero, UUID operationId,
                               Remplacement demande, AuteurInfo auteur) {
        if (demande == null) {
            throw new IllegalArgumentException("La demande est obligatoire.");
        }
        Operation op = operation(codeProcedure, numero, operationId, true);
        Set<UUID> cibles = new LinkedHashSet<>();
        if (demande.typeDocumentIds() != null) {
            for (UUID id : demande.typeDocumentIds()) {
                if (id != null) cibles.add(id);
            }
        }

        List<OperationDocumentExige> existants = documentExigeRepository.findByOperationId(op.getId());
        List<String> avant = existants.stream()
                .map(d -> String.valueOf(d.getTypeDocument().getId()))
                .sorted()
                .toList();

        List<TypeDocument> types = new ArrayList<>();
        for (UUID tid : cibles) {
            TypeDocument t = typeDocumentRepository.findById(tid).orElse(null);
            if (t == null) {
                throw new RessourceIntrouvableException("Type de document introuvable : " + tid + ".");
            }
            types.add(t);
        }

        documentExigeRepository.deleteByOperationId(op.getId());
        documentExigeRepository.flush();

        List<OperationDocumentExige> nouvelles = new ArrayList<>();
        for (TypeDocument t : types) {
            OperationDocumentExige o = new OperationDocumentExige();
            o.setOperation(op);
            o.setTypeDocument(t);
            nouvelles.add(documentExigeRepository.save(o));
        }

        List<String> apres = nouvelles.stream()
                .map(d -> String.valueOf(d.getTypeDocument().getId()))
                .sorted()
                .toList();

        auditService.enregistrerSucces(ENTITE, op.getId(), "REMPLACEMENT",
                AuditService.jsonObjet("typeDocumentIds", String.join(",", avant)),
                AuditService.jsonObjet("typeDocumentIds", String.join(",", apres)),
                auteur);

        return nouvelles.stream().map(OperationDocumentExigeService::vue).toList();
    }

    // ------------------------------------------------------------------

    private Operation operation(String codeProcedure, int numero, UUID operationId, boolean exigerModifiable) {
        String c = exigerTexte(codeProcedure, "Le code de la procédure est obligatoire.").toUpperCase(Locale.ROOT);
        Procedure p = procedureRepository.findByCode(c);
        if (p == null) {
            throw new RessourceIntrouvableException("Procédure '" + c + "' introuvable.");
        }
        ProcedureVersion v = versionRepository.findByProcedureAndVersionNumero(p, numero);
        if (v == null) {
            throw new RessourceIntrouvableException(
                    "Version " + numero + " introuvable pour la procédure '" + p.getCode() + "'.");
        }
        if (exigerModifiable) {
            String raison = raisonVerrou(v);
            if (raison != null) {
                throw new ConflitException(raison);
            }
        }
        Operation op = operationRepository.findById(operationId).orElse(null);
        if (op == null || op.getProcedureVersion() == null
                || !v.getId().equals(op.getProcedureVersion().getId())) {
            throw new RessourceIntrouvableException("Opération introuvable dans cette version.");
        }
        return op;
    }

    private String raisonVerrou(ProcedureVersion v) {
        if (v.getStatut() != StatutVersion.BROUILLON) {
            return "La version " + v.getVersionNumero() + " est " + v.getStatut()
                    + " : elle est figée. Créez une nouvelle version pour la modifier.";
        }
        if (v.getId() != null && usageRepository.existsByProcedureVersionId(v.getId())) {
            return "La version " + v.getVersionNumero()
                    + " est utilisée par des dossiers : elle n'est plus modifiable.";
        }
        return null;
    }

    private static Vue vue(OperationDocumentExige d) {
        TypeDocument t = d.getTypeDocument();
        return new Vue(d.getId(),
                t == null ? null : t.getId(),
                t == null ? null : t.getNom());
    }

    private static String exigerTexte(String valeur, String message) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return valeur.trim();
    }
}
