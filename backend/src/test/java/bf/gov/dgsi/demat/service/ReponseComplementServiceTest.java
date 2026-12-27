package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.DecisionOperation;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Operation;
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
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReponseComplementServiceTest {

    @Mock private DossierRepository dossierRepository;
    @Mock private CircuitOperationService circuitOperationService;
    @Mock private DossierService dossierService;
    @Mock private AuditService auditService;

    private ReponseComplementService service;

    @BeforeEach
    void setUp() {
        service = new ReponseComplementService(dossierRepository, circuitOperationService,
                dossierService, auditService);
        lenient().when(dossierService.transitionnerEtat(
                        any(Dossier.class), any(StatutDossier.class), any(), any(AuteurInfo.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private Dossier dossier(StatutDossier statut, String codeSuivi) {
        Dossier d = new Dossier();
        d.setId(UUID.randomUUID());
        d.setReference("D-0042");
        d.setCodeSuivi(codeSuivi);
        d.setUsagerId("citoyen1");
        d.setStatut(statut);
        return d;
    }

    private Operation operation() {
        Operation o = new Operation();
        o.setId(UUID.randomUUID());
        o.setCode("VERIF");
        o.setOrdre(2);
        return o;
    }

    private HistoriqueOperation complementFerme(String agentId, String agentNom) {
        HistoriqueOperation h = new HistoriqueOperation();
        h.setCourante(false);
        h.setDecision(DecisionOperation.COMPLEMENT_DEMANDE);
        h.setOperation(operation());
        h.setPrisEnChargeParId(agentId);
        h.setPrisEnChargeParNom(agentNom);
        return h;
    }

    @Test
    void reponseNominaleReouvreLOperationAvecAgentPrecedent() {
        Dossier d = dossier(StatutDossier.EN_ATTENTE_COMPLEMENT, "K7M2-9QXA");
        HistoriqueOperation h = complementFerme("awa", "Awa Traoré");
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireHistorique(d.getId())).thenReturn(List.of(h));

        Dossier resultat = service.repondre("D-0042", "K7M2-9QXA", "Nouveau scan");

        assertSame(d, resultat);
        verify(circuitOperationService).ouvrirAvecAgentPrecedent(
                eq(d), eq(h.getOperation()), any(AuteurInfo.class), eq("awa"), eq("Awa Traoré"));
        verify(dossierService).transitionnerEtat(
                eq(d), eq(StatutDossier.EN_COURS), eq("Nouveau scan"), any(AuteurInfo.class));
        verify(auditService).enregistrerSucces(
                eq("DOSSIER"), any(), eq("REPONSE_COMPLEMENT"),
                isNull(), contains("VERIF"), any(AuteurInfo.class));
    }

    @Test
    void codeSuiviInvalideLeveUneRessourceIntrouvable() {
        Dossier d = dossier(StatutDossier.EN_ATTENTE_COMPLEMENT, "K7M2-9QXA");
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);

        assertThrows(RessourceIntrouvableException.class,
                () -> service.repondre("D-0042", "MAUVAIS", "Test"));
        verify(circuitOperationService, never()).ouvrirAvecAgentPrecedent(any(), any(), any(), any(), any());
    }

    @Test
    void dossierIntrouvableLeveUneRessourceIntrouvable() {
        when(dossierRepository.findByReference("D-0042")).thenReturn(null);

        assertThrows(RessourceIntrouvableException.class,
                () -> service.repondre("D-0042", "K7M2-9QXA", "Test"));
    }

    @Test
    void codeSuiviNulDansDossierLeveUneRessourceIntrouvable() {
        Dossier d = dossier(StatutDossier.EN_ATTENTE_COMPLEMENT, null);
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);

        assertThrows(RessourceIntrouvableException.class,
                () -> service.repondre("D-0042", "K7M2-9QXA", "Test"));
    }

    @Test
    void statutInvalideLeveUnConflit() {
        Dossier d = dossier(StatutDossier.EN_COURS, "K7M2-9QXA");
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);

        assertThrows(ConflitException.class,
                () -> service.repondre("D-0042", "K7M2-9QXA", "Test"));
        verify(circuitOperationService, never()).ouvrirAvecAgentPrecedent(any(), any(), any(), any(), any());
    }

    @Test
    void sansHistoriqueComplementLeveUneIllegalState() {
        Dossier d = dossier(StatutDossier.EN_ATTENTE_COMPLEMENT, "K7M2-9QXA");
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireHistorique(d.getId())).thenReturn(List.of());

        assertThrows(IllegalStateException.class,
                () -> service.repondre("D-0042", "K7M2-9QXA", "Test"));
    }

    @Test
    void codeSuiviEstSensibleALaCasse() {
        Dossier d = dossier(StatutDossier.EN_ATTENTE_COMPLEMENT, "K7M2-9QXA");
        HistoriqueOperation h = complementFerme("awa", "Awa Traoré");
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireHistorique(d.getId())).thenReturn(List.of(h));

        service.repondre("D-0042", "k7m2-9qxa", null);

        verify(circuitOperationService).ouvrirAvecAgentPrecedent(
                eq(d), eq(h.getOperation()), any(AuteurInfo.class), eq("awa"), eq("Awa Traoré"));
    }

    @Test
    void validationsDEntree() {
        assertThrows(IllegalArgumentException.class,
                () -> service.repondre(null, "K7M2-9QXA", "Test"));
        assertThrows(IllegalArgumentException.class,
                () -> service.repondre(" ", "K7M2-9QXA", "Test"));
        assertThrows(IllegalArgumentException.class,
                () -> service.repondre("D-0042", null, "Test"));
        assertThrows(IllegalArgumentException.class,
                () -> service.repondre("D-0042", " ", "Test"));
    }

    @Test
    void codeSuiviEstGenereAuFormatAttendu() {
        String code = DossierService.genererCodeSuivi();
        assertEquals(9, code.length());
        assertEquals('-', code.charAt(4));
        for (int i = 0; i < 9; i++) {
            if (i == 4) continue;
            char c = code.charAt(i);
            assertTrue("ABCDEFGHJKLMNPQRSTUVWXYZ23456789".indexOf(c) >= 0,
                    "Caractère inattendu : " + c);
        }
    }
}
