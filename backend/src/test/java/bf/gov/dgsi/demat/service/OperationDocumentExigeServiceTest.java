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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OperationDocumentExigeServiceTest {

    @Mock private ProcedureRepository procedureRepository;
    @Mock private ProcedureVersionRepository versionRepository;
    @Mock private OperationRepository operationRepository;
    @Mock private OperationDocumentExigeRepository documentExigeRepository;
    @Mock private TypeDocumentRepository typeDocumentRepository;
    @Mock private DossierVersionUsageRepository usageRepository;
    @Mock private AuditService auditService;

    private OperationDocumentExigeService service;

    private final AuteurInfo admin = new AuteurInfo("kc-1", "admin", "ADMIN", null, null);
    private Procedure procedure;
    private ProcedureVersion version;
    private Operation operation;

    @BeforeEach
    void setUp() {
        service = new OperationDocumentExigeService(procedureRepository, versionRepository,
                operationRepository, documentExigeRepository, typeDocumentRepository,
                usageRepository, auditService);

        procedure = new Procedure();
        procedure.setId(UUID.randomUUID());
        procedure.setCode("CASIER_JUD");
        version = new ProcedureVersion();
        version.setId(UUID.randomUUID());
        version.setProcedure(procedure);
        version.setVersionNumero(2);
        version.setStatut(StatutVersion.BROUILLON);
        operation = new Operation();
        operation.setId(UUID.randomUUID());
        operation.setProcedureVersion(version);
        operation.setCode("DEPOT");

        lenient().when(procedureRepository.findByCode("CASIER_JUD")).thenReturn(procedure);
        lenient().when(versionRepository.findByProcedureAndVersionNumero(procedure, 2)).thenReturn(version);
        lenient().when(usageRepository.existsByProcedureVersionId(version.getId())).thenReturn(false);
        lenient().when(operationRepository.findById(operation.getId())).thenReturn(Optional.of(operation));
    }

    private TypeDocument type(String nom) {
        TypeDocument t = new TypeDocument();
        t.setId(UUID.randomUUID());
        t.setNom(nom);
        return t;
    }

    @Test
    void listerRetourneLesDocumentsExiges() {
        TypeDocument t = type("Acte de naissance");
        OperationDocumentExige o = new OperationDocumentExige();
        o.setId(UUID.randomUUID());
        o.setOperation(operation);
        o.setTypeDocument(t);
        lenient().when(documentExigeRepository.findByOperationId(operation.getId())).thenReturn(List.of(o));

        List<Vue> vues = service.lister("CASIER_JUD", 2, operation.getId());
        assertEquals(1, vues.size());
        assertEquals("Acte de naissance", vues.get(0).typeDocumentNom());
    }

    @Test
    void remplacerDedoublonneEtAudite() {
        TypeDocument t1 = type("Acte de naissance");
        TypeDocument t2 = type("Acte délivré");
        lenient().when(documentExigeRepository.findByOperationId(operation.getId())).thenReturn(List.of());
        lenient().when(typeDocumentRepository.findById(t1.getId())).thenReturn(Optional.of(t1));
        lenient().when(typeDocumentRepository.findById(t2.getId())).thenReturn(Optional.of(t2));
        lenient().when(documentExigeRepository.save(any(OperationDocumentExige.class)))
                .thenAnswer(inv -> {
                    OperationDocumentExige o = inv.getArgument(0);
                    if (o.getId() == null) o.setId(UUID.randomUUID());
                    return o;
                });

        List<Vue> vues = service.remplacer("CASIER_JUD", 2, operation.getId(),
                new Remplacement(List.of(t1.getId(), t2.getId(), t1.getId())), admin);

        assertEquals(2, vues.size());
        verify(auditService).enregistrerSucces(eq("OPERATION_DOCUMENT_EXIGE"), eq(operation.getId()),
                eq("REMPLACEMENT"), any(), any(), eq(admin));
    }

    @Test
    void remplacerAvecTypeInconnuEchoue() {
        UUID inconnu = UUID.randomUUID();
        lenient().when(documentExigeRepository.findByOperationId(operation.getId())).thenReturn(List.of());
        lenient().when(typeDocumentRepository.findById(inconnu)).thenReturn(Optional.empty());

        assertThrows(RessourceIntrouvableException.class,
                () -> service.remplacer("CASIER_JUD", 2, operation.getId(),
                        new Remplacement(List.of(inconnu)), admin));
    }

    @Test
    void remplacerSurVersionUtiliseeEchoue() {
        lenient().when(usageRepository.existsByProcedureVersionId(version.getId())).thenReturn(true);
        assertThrows(ConflitException.class,
                () -> service.remplacer("CASIER_JUD", 2, operation.getId(),
                        new Remplacement(List.of(UUID.randomUUID())), admin));
    }
}
