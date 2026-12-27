package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.DecisionOperation;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.document.repo.DocumentRepository;
import bf.gov.dgsi.demat.document.TypeDocument;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.procedure.OperationDocumentExige;
import bf.gov.dgsi.demat.procedure.repo.OperationDocumentExigeRepository;
import bf.gov.dgsi.demat.dossier.repo.HistoriqueOperationRepository;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.repo.OperationCircuitRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SoumissionServiceTest {

    @Mock private OperationCircuitRepository operationCircuitRepository;
    @Mock private CircuitOperationService circuitOperationService;
    @Mock private HistoriqueOperationRepository historiqueRepository;
    @Mock private DossierRepository dossierRepository;
    @Mock private ChampValeurService champValeurService;
    @Mock private OperationDocumentExigeRepository documentExigeRepository;
    @Mock private DocumentRepository documentRepository;

    private SoumissionService service;

    private final AuteurInfo agent = AuteurInfo.of("citoyen1", "USAGER");

    @BeforeEach
    void setUp() {
        service = new SoumissionService(operationCircuitRepository,
                circuitOperationService, historiqueRepository, dossierRepository,
                champValeurService, documentExigeRepository, documentRepository);
        lenient().when(historiqueRepository.save(any(HistoriqueOperation.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        lenient().when(documentExigeRepository.findByOperationId(any())).thenReturn(List.of());
    }

    private Dossier dossier() {
        Dossier d = new Dossier();
        d.setId(UUID.randomUUID());
        d.setReference("D-0042");
        d.setUsagerId("citoyen1");
        d.setUsagerNom("Fatimata Ilboudo");
        ProcedureVersion v = new ProcedureVersion();
        v.setId(UUID.randomUUID());
        d.setProcedureVersion(v);
        return d;
    }

    private Operation operation(int ordre, String code) {
        Operation o = new Operation();
        o.setId(UUID.randomUUID());
        o.setOrdre(ordre);
        o.setCode(code);
        return o;
    }

    @Test
    void demarrerFermeDepotEtOuvreVerification() {
        Dossier d = dossier();
        Operation depot = operation(1, "DEPOT");
        Operation verif = operation(2, "VERIF");
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.empty());
        when(operationCircuitRepository.findAllOrdered(d.getProcedureVersion().getId()))
                .thenReturn(List.of(depot, verif));

        service.demarrer(d, agent);

        ArgumentCaptor<HistoriqueOperation> captor = ArgumentCaptor.forClass(HistoriqueOperation.class);
        verify(historiqueRepository).save(captor.capture());
        HistoriqueOperation ligne1 = captor.getValue();
        assertEquals(DecisionOperation.VALIDE, ligne1.getDecision());
        assertFalse(ligne1.getCourante());
        assertEquals("citoyen1", ligne1.getPrisEnChargeParId());
        assertEquals("Fatimata Ilboudo", ligne1.getPrisEnChargeParNom());
        assertNotNull(ligne1.getDateDecision());

        verify(circuitOperationService).ouvrir(eq(d), eq(verif), eq(agent));
    }

    @Test
    void demarrerAvecUneSeuleOperationFermeSansOuvrir() {
        Dossier d = dossier();
        Operation seule = operation(1, "UNIQUE");
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.empty());
        when(operationCircuitRepository.findAllOrdered(d.getProcedureVersion().getId()))
                .thenReturn(List.of(seule));

        service.demarrer(d, agent);

        verify(historiqueRepository).save(any(HistoriqueOperation.class));
        verify(circuitOperationService, never()).ouvrir(any(), any(), any());
        assertSame(seule, d.getOperationCourante());
        verify(dossierRepository).save(d);
    }

    @Test
    void demarrerEstIdempotentSiCouranteExiste() {
        Dossier d = dossier();
        when(circuitOperationService.lireCourante(d.getId()))
                .thenReturn(Optional.of(new HistoriqueOperation()));

        service.demarrer(d, agent);

        verify(historiqueRepository, never()).save(any());
        verify(circuitOperationService, never()).ouvrir(any(), any(), any());
    }

    @Test
    void demarrerSansAucuneOperationLeveUneIllegalState() {
        Dossier d = dossier();
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.empty());
        when(operationCircuitRepository.findAllOrdered(d.getProcedureVersion().getId()))
                .thenReturn(List.of());

        assertThrows(IllegalStateException.class, () -> service.demarrer(d, agent));
    }

    @Test
    void demarrerRefuseDossierNulOuAuteurNul() {
        assertThrows(IllegalArgumentException.class, () -> service.demarrer(null, agent));
        assertThrows(IllegalArgumentException.class,
                () -> service.demarrer(dossier(), null));
        assertThrows(IllegalArgumentException.class,
                () -> service.demarrer(dossier(), AuteurInfo.of("", "USAGER")));
    }

    @Test
    void demarrerRefuseSiChampsObligatoiresManquants() {
        Dossier d = dossier();
        Operation depot = operation(1, "DEPOT");
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.empty());
        when(operationCircuitRepository.findAllOrdered(d.getProcedureVersion().getId()))
                .thenReturn(List.of(depot));
        doThrow(new ChampValidationException(List.of("Le champ « NOM » est obligatoire.")))
                .when(champValeurService).validerCompletude(d, depot);

        assertThrows(ChampValidationException.class, () -> service.demarrer(d, agent));
        verify(historiqueRepository, never()).save(any());
    }

    @Test
    void demarrerRefuseSiDocumentExigeManquant() {
        Dossier d = dossier();
        Operation depot = operation(1, "DEPOT");
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.empty());
        when(operationCircuitRepository.findAllOrdered(d.getProcedureVersion().getId()))
                .thenReturn(List.of(depot));

        TypeDocument type = new TypeDocument();
        type.setId(UUID.randomUUID());
        type.setNom("Acte de naissance");
        OperationDocumentExige exige = new OperationDocumentExige();
        exige.setOperation(depot);
        exige.setTypeDocument(type);
        when(documentExigeRepository.findByOperationId(depot.getId())).thenReturn(List.of(exige));
        when(documentRepository.existsByDossierIdAndTypeDocumentId(d.getId(), type.getId())).thenReturn(false);

        assertThrows(ChampValidationException.class, () -> service.demarrer(d, agent));
        verify(historiqueRepository, never()).save(any());
    }

    @Test
    void demarrerPasseSiDocumentExigePresent() {
        Dossier d = dossier();
        Operation depot = operation(1, "DEPOT");
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.empty());
        when(operationCircuitRepository.findAllOrdered(d.getProcedureVersion().getId()))
                .thenReturn(List.of(depot));

        TypeDocument type = new TypeDocument();
        type.setId(UUID.randomUUID());
        type.setNom("Acte de naissance");
        OperationDocumentExige exige = new OperationDocumentExige();
        exige.setOperation(depot);
        exige.setTypeDocument(type);
        when(documentExigeRepository.findByOperationId(depot.getId())).thenReturn(List.of(exige));
        when(documentRepository.existsByDossierIdAndTypeDocumentId(d.getId(), type.getId())).thenReturn(true);

        service.demarrer(d, agent);
        verify(historiqueRepository).save(any(HistoriqueOperation.class));
    }

}
