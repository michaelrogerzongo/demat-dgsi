package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.utilisateur.AffectationService;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.repo.HistoriqueOperationRepository;
import bf.gov.dgsi.demat.dto.OperationIntervenantAdminDto.*;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.OperationIntervenant;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.StatutVersion;
import bf.gov.dgsi.demat.procedure.repo.OperationIntervenantRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureVersionRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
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
class OperationIntervenantServiceTest {

    @Mock private ProcedureRepository procedureRepository;
    @Mock private ProcedureVersionRepository versionRepository;
    @Mock private OperationRepository operationRepository;
    @Mock private OperationIntervenantRepository intervenantRepository;
    @Mock private UtilisateurRepository utilisateurRepository;
    @Mock private HistoriqueOperationRepository historiqueRepository;
    @Mock private AuditService auditService;

    private OperationIntervenantService service;

    private final AuteurInfo admin = new AuteurInfo("kc-1", "admin", "ADMIN", null, null);
    private Procedure procedure;
    private ProcedureVersion version;
    private Operation operation;

    @Mock private AffectationService affectations;

    @BeforeEach
    void setUp() {
        service = new OperationIntervenantService(procedureRepository, versionRepository,
                operationRepository, intervenantRepository, utilisateurRepository,
                historiqueRepository, auditService, affectations);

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
        operation.setCode("VERIF");

        lenient().when(procedureRepository.findByCode("CASIER_JUD")).thenReturn(procedure);
        lenient().when(versionRepository.findByProcedureAndVersionNumero(procedure, 2)).thenReturn(version);
        lenient().when(versionRepository.findByProcedureOrderByVersionNumero(procedure)).thenReturn(List.of(version));
        lenient().when(operationRepository.findById(operation.getId())).thenReturn(Optional.of(operation));
    }

    private Utilisateur utilisateur(String nom) {
        Utilisateur u = new Utilisateur();
        u.setId(UUID.randomUUID());
        u.setNom(nom);
        return u;
    }

    @Test
    void listerRetourneLesIntervenantsDeLOperation() {
        Utilisateur u = utilisateur("Awa");
        OperationIntervenant oi = new OperationIntervenant();
        oi.setId(UUID.randomUUID());
        oi.setOperation(operation);
        oi.setUtilisateur(u);
        lenient().when(intervenantRepository.findByOperationId(operation.getId())).thenReturn(List.of(oi));

        List<Vue> vues = service.lister("CASIER_JUD", 2, operation.getId());
        assertEquals(1, vues.size());
        assertEquals("Awa", vues.get(0).utilisateurNom());
    }

    @Test
    void remplacerDedoublonneEtAudite() {
        Utilisateur u1 = utilisateur("Awa");
        Utilisateur u2 = utilisateur("Salimata");
        lenient().when(intervenantRepository.findByOperationId(operation.getId())).thenReturn(List.of());
        lenient().when(utilisateurRepository.findById(u1.getId())).thenReturn(Optional.of(u1));
        lenient().when(utilisateurRepository.findById(u2.getId())).thenReturn(Optional.of(u2));
        lenient().when(intervenantRepository.save(any(OperationIntervenant.class)))
                .thenAnswer(inv -> {
                    OperationIntervenant oi = inv.getArgument(0);
                    if (oi.getId() == null) oi.setId(UUID.randomUUID());
                    return oi;
                });

        List<Vue> vues = service.remplacer("CASIER_JUD", 2, operation.getId(),
                new Remplacement(List.of(u1.getId(), u2.getId(), u1.getId())), admin);

        assertEquals(2, vues.size());
        verify(auditService).enregistrerSucces(eq("OPERATION_INTERVENANT"), eq(operation.getId()),
                eq("REMPLACEMENT"), any(), any(), eq(admin));
    }

    @Test
    void remplacerAvecUtilisateurInconnuEchoue() {
        UUID inconnu = UUID.randomUUID();
        lenient().when(intervenantRepository.findByOperationId(operation.getId())).thenReturn(List.of());
        lenient().when(utilisateurRepository.findById(inconnu)).thenReturn(Optional.empty());

        assertThrows(RessourceIntrouvableException.class,
                () -> service.remplacer("CASIER_JUD", 2, operation.getId(),
                        new Remplacement(List.of(inconnu)), admin));
    }

    @Test
    void remplacerSurVersionEnVigueurVautPourToutesLesVersions() {
        version.setStatut(StatutVersion.EN_VIGUEUR);
        ProcedureVersion brouillon = new ProcedureVersion();
        brouillon.setId(UUID.randomUUID());
        brouillon.setProcedure(procedure);
        Operation copie = new Operation();
        copie.setId(UUID.randomUUID());
        copie.setCode("VERIF");
        lenient().when(versionRepository.findByProcedureOrderByVersionNumero(procedure))
                .thenReturn(List.of(version, brouillon));
        lenient().when(operationRepository.findByProcedureVersionAndCode(brouillon, "VERIF")).thenReturn(copie);
        Utilisateur u = utilisateur("Awa");
        lenient().when(utilisateurRepository.findById(u.getId())).thenReturn(Optional.of(u));
        lenient().when(intervenantRepository.save(any(OperationIntervenant.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        List<Vue> vues = service.remplacer("CASIER_JUD", 2, operation.getId(),
                new Remplacement(List.of(u.getId())), admin);

        assertEquals(1, vues.size());
        verify(intervenantRepository).deleteByOperationId(operation.getId());
        verify(intervenantRepository).deleteByOperationId(copie.getId());
        verify(intervenantRepository, org.mockito.Mockito.times(2)).save(any(OperationIntervenant.class));
    }

    @Test
    void retirerUnAgentQuiADossierEnMainEchoue() {
        Utilisateur u = utilisateur("Awa");
        OperationIntervenant oi = new OperationIntervenant();
        oi.setOperation(operation);
        oi.setUtilisateur(u);
        lenient().when(intervenantRepository.findByOperationId(operation.getId())).thenReturn(List.of(oi));
        Dossier d = new Dossier();
        d.setReference("D-0042");
        HistoriqueOperation h = new HistoriqueOperation();
        h.setDossier(d);
        lenient().when(historiqueRepository.findByOperationIdInAndPrisEnChargeParIdInAndCouranteTrueAndDecisionIsNull(
                any(), eq(java.util.Set.of(u.getId().toString())))).thenReturn(List.of(h));

        ConflitException e = assertThrows(ConflitException.class,
                () -> service.remplacer("CASIER_JUD", 2, operation.getId(), new Remplacement(List.of()), admin));
        assertTrue(e.getMessage().contains("D-0042"));
        verify(intervenantRepository, org.mockito.Mockito.never()).deleteByOperationId(any());
    }

    @Test
    void remplacerAvecListeVideSupprimeTousLesIntervenants() {
        lenient().when(intervenantRepository.findByOperationId(operation.getId())).thenReturn(List.of());

        List<Vue> vues = service.remplacer("CASIER_JUD", 2, operation.getId(),
                new Remplacement(List.of()), admin);

        assertTrue(vues.isEmpty());
        verify(intervenantRepository).deleteByOperationId(operation.getId());
    }
}
