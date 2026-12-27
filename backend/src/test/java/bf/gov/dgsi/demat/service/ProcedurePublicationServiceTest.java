package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dto.ProcedurePublicationDto;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.StatutProcedure;
import bf.gov.dgsi.demat.procedure.StatutVersion;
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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ProcedurePublicationServiceTest {

    @Mock private ProcedureRepository procedureRepository;
    @Mock private ProcedureVersionRepository versionRepository;
    @Mock private OperationRepository operationRepository;
    @Mock private AuditService auditService;
    @Mock private bf.gov.dgsi.demat.procedure.repo.ChampRepository champRepository;

    private ProcedurePublicationService service;

    private final AuteurInfo awa = new AuteurInfo("kc-awa", "Awa Traoré", "ADMIN", null, null);

    private Procedure procedure;
    private ProcedureVersion v1;
    private ProcedureVersion v2;
    private Operation opActive;

    @BeforeEach
    void setUp() {
        service = new ProcedurePublicationService(procedureRepository, versionRepository,
                operationRepository, auditService, champRepository, org.mockito.Mockito.mock(ModeleActeService.class));
        lenient().when(champRepository.findByOperationOrderByOrdre(any()))
                .thenReturn(List.of(new bf.gov.dgsi.demat.procedure.Champ()));

        procedure = new Procedure();
        procedure.setId(UUID.randomUUID());
        procedure.setCode("CASIER_JUD");
        procedure.setLibelle("Casier judiciaire");
        procedure.setStatut(StatutProcedure.BROUILLON);
        procedure.setActive(true);

        v1 = new ProcedureVersion();
        v1.setId(UUID.randomUUID());
        v1.setProcedure(procedure);
        v1.setVersionNumero(1);
        v1.setStatut(StatutVersion.EN_VIGUEUR);

        v2 = new ProcedureVersion();
        v2.setId(UUID.randomUUID());
        v2.setProcedure(procedure);
        v2.setVersionNumero(2);
        v2.setStatut(StatutVersion.BROUILLON);

        opActive = new Operation();
        opActive.setId(UUID.randomUUID());
        opActive.setActive(true);

        lenient().when(procedureRepository.findByCode("CASIER_JUD")).thenReturn(procedure);
        lenient().when(procedureRepository.save(any(Procedure.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(versionRepository.save(any(ProcedureVersion.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(operationRepository.findByProcedureVersionOrderByOrdre(any())).thenReturn(List.of(opActive));
        lenient().when(versionRepository.findByProcedureOrderByVersionNumero(procedure))
                .thenReturn(List.of(v1, v2));
    }

    @Test
    void publierVersionBrouillonLaMetEnVigueurEtPublieLaProcedure() {
        lenient().when(versionRepository.findByProcedureAndVersionNumero(procedure, 2)).thenReturn(v2);

        ProcedurePublicationDto dto = service.publier("CASIER_JUD", 2, awa);

        assertEquals("CASIER_JUD", dto.procedureCode());
        assertEquals(2, dto.versionNumero());
        assertEquals("EN_VIGUEUR", dto.statut());
        assertNotNull(dto.datePublication());

        assertEquals(StatutVersion.EN_VIGUEUR, v2.getStatut());
        assertEquals(StatutProcedure.PUBLIEE, procedure.getStatut());
        assertTrue(procedure.getActive());
    }

    @Test
    void publierRemplaceLaVersionEnVigueurPrecedente() {
        lenient().when(versionRepository.findByProcedureAndVersionNumero(procedure, 2)).thenReturn(v2);

        service.publier("CASIER_JUD", 2, awa);

        assertEquals(StatutVersion.REMPLACEE, v1.getStatut());
        assertEquals(StatutVersion.EN_VIGUEUR, v2.getStatut());
    }

    @Test
    void publierRefuseUneVersionDejaEnVigueur() {
        lenient().when(versionRepository.findByProcedureAndVersionNumero(procedure, 1)).thenReturn(v1);

        assertThrows(ConflitException.class, () -> service.publier("CASIER_JUD", 1, awa));
        verify(procedureRepository, never()).save(any());
    }

    @Test
    void publierRefuseUneVersionRemplacee() {
        ProcedureVersion v3 = new ProcedureVersion();
        v3.setId(UUID.randomUUID());
        v3.setProcedure(procedure);
        v3.setVersionNumero(3);
        v3.setStatut(StatutVersion.REMPLACEE);
        lenient().when(versionRepository.findByProcedureAndVersionNumero(procedure, 3)).thenReturn(v3);

        assertThrows(ConflitException.class, () -> service.publier("CASIER_JUD", 3, awa));
    }

    @Test
    void publierRefuseSiAucuneOperationActive() {
        lenient().when(versionRepository.findByProcedureAndVersionNumero(procedure, 2)).thenReturn(v2);
        Operation opInactive = new Operation();
        opInactive.setId(UUID.randomUUID());
        opInactive.setActive(false);
        lenient().when(operationRepository.findByProcedureVersionOrderByOrdre(v2))
                .thenReturn(List.of(opInactive));

        assertThrows(ConflitException.class, () -> service.publier("CASIER_JUD", 2, awa));
    }

    @Test
    void publierEchoueSurProcedureInconnue() {
        lenient().when(procedureRepository.findByCode("INCONNU")).thenReturn(null);
        assertThrows(RessourceIntrouvableException.class,
                () -> service.publier("INCONNU", 1, awa));
    }

    @Test
    void publierEchoueSurVersionInconnue() {
        lenient().when(versionRepository.findByProcedureAndVersionNumero(procedure, 99)).thenReturn(null);
        assertThrows(RessourceIntrouvableException.class,
                () -> service.publier("CASIER_JUD", 99, awa));
    }

    @Test
    void publierAuditeLaPublicationEtLeRemplacement() {
        lenient().when(versionRepository.findByProcedureAndVersionNumero(procedure, 2)).thenReturn(v2);

        service.publier("CASIER_JUD", 2, awa);

        verify(auditService).enregistrerSucces(eq("PROCEDURE_VERSION"), eq(v1.getId()),
                eq("REMPLACEMENT"), any(), any(), eq(awa));
        verify(auditService).enregistrerSucces(eq("PROCEDURE_VERSION"), eq(v2.getId()),
                eq("PUBLICATION"), any(), any(), eq(awa));
    }

    @Test
    void publierRefuseUneVersionSansChamp() {
        lenient().when(versionRepository.findByProcedureAndVersionNumero(procedure, 2)).thenReturn(v2);
        lenient().when(champRepository.findByOperationOrderByOrdre(any())).thenReturn(List.of());
        assertThrows(ConflitException.class, () -> service.publier("CASIER_JUD", 2, awa));
        assertEquals(StatutVersion.EN_VIGUEUR, v1.getStatut());
    }
}
