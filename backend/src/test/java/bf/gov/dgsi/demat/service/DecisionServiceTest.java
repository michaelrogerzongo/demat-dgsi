package bf.gov.dgsi.demat.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import bf.gov.dgsi.demat.security.HabilitationService;
import bf.gov.dgsi.demat.dossier.DecisionOperation;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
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
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DecisionServiceTest {

    @Mock private DossierRepository dossierRepository;
    @Mock private CircuitOperationService circuitOperationService;
    @Mock private DossierService dossierService;
    @Mock private OperationCircuitRepository operationCircuitRepository;
    @Mock private AuditService auditService;

    private DecisionService service;

    private final AuteurInfo agent =
            new AuteurInfo("awa", "Awa Traoré", "AGENT", "10.0.0.1", "JUnit");

    @Mock private HabilitationService habilitation;
    @Mock private ActeDelivreService acteService;

    @BeforeEach
    void setUp() {
        service = new DecisionService(dossierRepository, circuitOperationService,
                dossierService, operationCircuitRepository, auditService, habilitation, acteService);
        lenient().when(dossierService.transitionnerEtat(
                        any(Dossier.class), any(StatutDossier.class), any(), any(AuteurInfo.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private Dossier dossier(StatutDossier statut) {
        Dossier d = new Dossier();
        d.setId(UUID.randomUUID());
        d.setReference("D-0042");
        d.setRevision(1L);
        d.setStatut(statut);
        ProcedureVersion v = new ProcedureVersion();
        v.setId(UUID.randomUUID());
        d.setProcedureVersion(v);
        return d;
    }

    private HistoriqueOperation couranteAvec(Operation op) {
        HistoriqueOperation h = new HistoriqueOperation();
        h.setCourante(true);
        h.setOperation(op);
        return h;
    }

    private Operation operation(int ordre, String code) {
        Operation o = new Operation();
        o.setId(UUID.randomUUID());
        o.setOrdre(ordre);
        o.setCode(code);
        o.setLibelle("Op " + code);
        return o;
    }

    @Test
    void validerAvecOperationSuivanteOuvreLaSuivanteEtGardeEnCours() {
        Dossier d = dossier(StatutDossier.EN_COURS);
        Operation op1 = operation(1, "DEPOT");
        Operation op2 = operation(2, "VERIF");
        HistoriqueOperation h = couranteAvec(op1);
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.of(h));
        when(operationCircuitRepository.findSuivantes(
                d.getProcedureVersion().getId(), op1.getOrdre())).thenReturn(List.of(op2));

        Dossier resultat = service.decider("D-0042", 1L, DecisionOperation.VALIDE, null, agent);

        assertSame(d, resultat);
        verify(circuitOperationService).fermerCourante(eq(d), eq(DecisionOperation.VALIDE), isNull(), eq(agent));
        verify(circuitOperationService).ouvrir(eq(d), eq(op2), eq(agent));
        verify(dossierService, never()).transitionnerEtat(any(Dossier.class), any(StatutDossier.class), any(), any(AuteurInfo.class));
    }

    @Test
    void validerSurDerniereOperationPasseLeDossierAccepte() {
        Dossier d = dossier(StatutDossier.EN_COURS);
        Operation op3 = operation(3, "SIGNATURE");
        HistoriqueOperation h = couranteAvec(op3);
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.of(h));
        when(operationCircuitRepository.findSuivantes(
                d.getProcedureVersion().getId(), op3.getOrdre())).thenReturn(List.of());

        service.decider("D-0042", 1L, DecisionOperation.VALIDE, null, agent);

        verify(circuitOperationService).fermerCourante(eq(d), eq(DecisionOperation.VALIDE), isNull(), eq(agent));
        verify(circuitOperationService, never()).ouvrir(any(), any(), any());
        verify(dossierService).transitionnerEtat(eq(d), eq(StatutDossier.ACCEPTE), isNull(), eq(agent));
        verify(acteService).delivrerALaFin(d, false, agent);
    }

    @Test
    void uneDelivranceAvantLaFinNeCreePasEncoreLActe() {
        Dossier d = dossier(StatutDossier.EN_COURS);
        Operation op = operation(3, "DELIVRER");
        op.setTypeOperation("DELIVRANCE");
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.of(couranteAvec(op)));
        when(operationCircuitRepository.findSuivantes(d.getProcedureVersion().getId(), 3))
                .thenReturn(List.of(operation(4, "CLOTURE")));

        service.decider("D-0042", 1L, DecisionOperation.VALIDE, null, agent);

        verifyNoInteractions(acteService);
    }

    @Test
    void validerUneDelivranceCreeLActe() {
        Dossier d = dossier(StatutDossier.EN_COURS);
        Operation op = operation(3, "DELIVRER");
        op.setTypeOperation("DELIVRANCE");
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.of(couranteAvec(op)));
        when(operationCircuitRepository.findSuivantes(d.getProcedureVersion().getId(), 3)).thenReturn(List.of());
        when(operationCircuitRepository.findAllOrdered(d.getProcedureVersion().getId())).thenReturn(List.of(op));

        service.decider("D-0042", 1L, DecisionOperation.VALIDE, null, agent);

        verify(dossierService).transitionnerEtat(eq(d), eq(StatutDossier.ACCEPTE), isNull(), eq(agent));
        verify(acteService).delivrerALaFin(d, true, agent);
    }

    @Test
    void refuserUneDelivranceNeCreePasDActe() {
        Dossier d = dossier(StatutDossier.EN_COURS);
        Operation op = operation(3, "DELIVRER");
        op.setTypeOperation("DELIVRANCE");
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.of(couranteAvec(op)));

        service.decider("D-0042", 1L, DecisionOperation.REFUSE, "Motif", agent);

        verifyNoInteractions(acteService);
    }

    @Test
    void refusePasseLeDossierRefuse() {
        Dossier d = dossier(StatutDossier.EN_COURS);
        Operation op = operation(2, "VERIF");
        HistoriqueOperation h = couranteAvec(op);
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.of(h));

        service.decider("D-0042", 1L, DecisionOperation.REFUSE, "Pièce illisible", agent);

        verify(circuitOperationService).fermerCourante(eq(d), eq(DecisionOperation.REFUSE), eq("Pièce illisible"), eq(agent));
        verify(dossierService).transitionnerEtat(eq(d), eq(StatutDossier.REFUSE), eq("Pièce illisible"), eq(agent));
        verify(circuitOperationService, never()).ouvrir(any(), any(), any());
    }

    @Test
    void complementDemandePasseLeDossierEnAttente() {
        Dossier d = dossier(StatutDossier.EN_COURS);
        Operation op = operation(2, "VERIF");
        HistoriqueOperation h = couranteAvec(op);
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.of(h));

        service.decider("D-0042", 1L, DecisionOperation.COMPLEMENT_DEMANDE, "Scan complet SVP", agent);

        verify(circuitOperationService).fermerCourante(eq(d), eq(DecisionOperation.COMPLEMENT_DEMANDE), eq("Scan complet SVP"), eq(agent));
        verify(dossierService).transitionnerEtat(eq(d), eq(StatutDossier.EN_ATTENTE_COMPLEMENT), eq("Scan complet SVP"), eq(agent));
        verify(circuitOperationService, never()).ouvrir(any(), any(), any());
    }

    @Test
    void revisionMismatchLeveUnConflitSansRienEcrire() {
        Dossier d = dossier(StatutDossier.EN_COURS);
        d.setRevision(3L);
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);

        ConflitException ex = assertThrows(ConflitException.class,
                () -> service.decider("D-0042", 1L, DecisionOperation.VALIDE, null, agent));

        assertTrue(ex.getMessage().contains("révision"));
        verify(circuitOperationService, never()).fermerCourante(any(), any(), any(), any());
    }

    @Test
    void statutNonEnCoursLeveUnConflit() {
        Dossier d = dossier(StatutDossier.SOUMIS);
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);

        assertThrows(ConflitException.class,
                () -> service.decider("D-0042", 1L, DecisionOperation.VALIDE, null, agent));
        verify(circuitOperationService, never()).fermerCourante(any(), any(), any(), any());
    }

    @Test
    void aucuneCouranteLeveUneIllegalState() {
        Dossier d = dossier(StatutDossier.EN_COURS);
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class,
                () -> service.decider("D-0042", 1L, DecisionOperation.VALIDE, null, agent));
    }

    @Test
    void couranteDejaFermeeLeveUnConflit() {
        Dossier d = dossier(StatutDossier.EN_COURS);
        HistoriqueOperation h = couranteAvec(operation(2, "VERIF"));
        h.setDecision(DecisionOperation.VALIDE);
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.of(h));

        assertThrows(ConflitException.class,
                () -> service.decider("D-0042", 1L, DecisionOperation.VALIDE, null, agent));
        verify(circuitOperationService, never()).fermerCourante(any(), any(), any(), any());
    }

    @Test
    void dossierIntrouvableLeveUneRessourceIntrouvable() {
        when(dossierRepository.findByReference("D-9999")).thenReturn(null);

        assertThrows(RessourceIntrouvableException.class,
                () -> service.decider("D-9999", 1L, DecisionOperation.VALIDE, null, agent));
    }

    @Test
    void usagerNePeutPasDecider() {
        AuteurInfo usager = AuteurInfo.of("citoyen", "USAGER");

        assertThrows(IllegalStateException.class,
                () -> service.decider("D-0042", 1L, DecisionOperation.VALIDE, null, usager));
        verify(dossierRepository, never()).findByReference(any());
    }

    @Test
    void validationsDEntree() {
        assertThrows(IllegalArgumentException.class,
                () -> service.decider(null, 1L, DecisionOperation.VALIDE, null, agent));
        assertThrows(IllegalArgumentException.class,
                () -> service.decider("D-0042", null, DecisionOperation.VALIDE, null, agent));
        assertThrows(IllegalArgumentException.class,
                () -> service.decider("D-0042", 1L, null, null, agent));
        assertThrows(IllegalArgumentException.class,
                () -> service.decider("D-0042", 1L, DecisionOperation.VALIDE, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> service.decider("D-0042", 1L, DecisionOperation.VALIDE, null, AuteurInfo.of("", "AGENT")));
        verify(circuitOperationService, never()).fermerCourante(any(), any(), any(), any());
    }

    @Test
    void auditCaptureLesInformationsDeDecision() {
        Dossier d = dossier(StatutDossier.EN_COURS);
        Operation op = operation(2, "VERIF");
        HistoriqueOperation h = couranteAvec(op);
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.of(h));
        when(operationCircuitRepository.findSuivantes(
                d.getProcedureVersion().getId(), op.getOrdre())).thenReturn(List.of());

        service.decider("D-0042", 1L, DecisionOperation.VALIDE, null, agent);

        ArgumentCaptor<String> nouvelle = ArgumentCaptor.forClass(String.class);
        verify(auditService).enregistrerSucces(
                eq("DOSSIER"), any(), eq("DECISION_OPERATION"),
                isNull(), nouvelle.capture(), eq(agent));
        assertTrue(nouvelle.getValue().contains("\"decision\":\"VALIDE\""));
        assertTrue(nouvelle.getValue().contains("\"operationCode\":\"VERIF\""));
    }

    @Test
    void deciderSurLeDossierDUnCollegueEstRefuse() {
        Dossier d = dossier(StatutDossier.EN_COURS);
        HistoriqueOperation h = couranteAvec(operation(2, "VERIF"));
        h.setPrisEnChargeParId("salimata");
        h.setPrisEnChargeParNom("Salimata");
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.of(h));

        assertThrows(bf.gov.dgsi.demat.exception.ConflitException.class,
                () -> service.decider("D-0042", 1L, DecisionOperation.VALIDE, null, agent));
        verify(circuitOperationService, never()).fermerCourante(any(), any(), any(), any());
    }

    @Test
    void deciderSansHabilitationEstRefuse() {
        Dossier d = dossier(StatutDossier.EN_COURS);
        Operation op = operation(2, "VERIF");
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.of(couranteAvec(op)));
        org.mockito.Mockito.doThrow(new bf.gov.dgsi.demat.security.HabilitationException("non"))
                .when(habilitation).exigerIntervenant(d, op, "awa");

        assertThrows(bf.gov.dgsi.demat.security.HabilitationException.class,
                () -> service.decider("D-0042", 1L, DecisionOperation.VALIDE, null, agent));
        verify(circuitOperationService, never()).fermerCourante(any(), any(), any(), any());
    }
}
