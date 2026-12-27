package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dossier.DecisionOperation;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dto.DossierSuiviPublicDto;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.service.CircuitOperationService;
import bf.gov.dgsi.demat.service.DossierService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SuiviPublicControllerTest {

    @Mock private DossierService dossierService;
    @Mock private CircuitOperationService circuitOperationService;

    private SuiviPublicController controller;

    @BeforeEach
    void setUp() {
        controller = new SuiviPublicController(dossierService, circuitOperationService);
    }

    private Dossier dossier(String codeSuivi) {
        Dossier d = new Dossier();
        d.setId(UUID.randomUUID());
        d.setReference("D-0050");
        d.setCodeSuivi(codeSuivi);
        d.setStatut(StatutDossier.EN_ATTENTE_COMPLEMENT);
        d.setDateDepot(Instant.parse("2026-12-14T10:00:00Z"));
        d.setDateDerniereModification(Instant.parse("2026-12-14T11:00:00Z"));
        d.setAgentInstructeurNom("agent");
        return d;
    }

    @Test
    void suivreNominalRetourneStatutEtDernierCommentaire() {
        Dossier d = dossier("K7M2-9QXA");
        HistoriqueOperation h = new HistoriqueOperation();
        h.setDecision(DecisionOperation.COMPLEMENT_DEMANDE);
        h.setCommentaire("Scan complet SVP");
        h.setDateDecision(Instant.parse("2026-12-14T11:00:00Z"));
        when(dossierService.findByReference("D-0050")).thenReturn(d);
        when(circuitOperationService.lireHistorique(d.getId())).thenReturn(List.of(h));

        ResponseEntity<DossierSuiviPublicDto> resp = controller.suivre("D-0050", "K7M2-9QXA");

        assertEquals(200, resp.getStatusCode().value());
        DossierSuiviPublicDto dto = resp.getBody();
        assertNotNull(dto);
        assertEquals("D-0050", dto.getReference());
        assertEquals(StatutDossier.EN_ATTENTE_COMPLEMENT, dto.getStatut());
        assertEquals("COMPLEMENT_DEMANDE", dto.getDerniereDecision());
        assertEquals("Scan complet SVP", dto.getDernierCommentaire());
        assertEquals("agent", dto.getAgentInstructeurNom());
    }

    @Test
    void numeroSeulDonneLEtatSansRienDePersonnel() {
        Dossier d = dossier("K7M2-9QXA");
        when(dossierService.findByReference("D-0050")).thenReturn(d);

        for (String code : new String[] {null, " "}) {
            DossierSuiviPublicDto dto = controller.suivre("D-0050", code).getBody();
            assertNotNull(dto);
            assertEquals(StatutDossier.EN_ATTENTE_COMPLEMENT, dto.getStatut());
            assertEquals(d.getDateDepot(), dto.getDateDepot());
            assertFalse(dto.isCodeVerifie());
            assertNull(dto.getAgentInstructeurNom());
            assertNull(dto.getDernierCommentaire());
            assertNull(dto.getDerniereDecision());
        }
        org.mockito.Mockito.verifyNoInteractions(circuitOperationService);
    }

    @Test
    void numeroSeulFonctionneSansCodeEnregistreMaisCacheLesBrouillons() {
        Dossier d = dossier(null);
        when(dossierService.findByReference("D-0050")).thenReturn(d);
        assertEquals(200, controller.suivre("D-0050", null).getStatusCode().value());

        d.setStatut(StatutDossier.BROUILLON);
        assertThrows(RessourceIntrouvableException.class, () -> controller.suivre("D-0050", null));
    }

    @Test
    void codeSuiviMauvaisLeve404() {
        Dossier d = dossier("K7M2-9QXA");
        when(dossierService.findByReference("D-0050")).thenReturn(d);

        assertThrows(RessourceIntrouvableException.class,
                () -> controller.suivre("D-0050", "MAUVAIS"));
    }

    @Test
    void dossierIntrouvableLeve404() {
        when(dossierService.findByReference("D-9999")).thenReturn(null);

        assertThrows(RessourceIntrouvableException.class,
                () -> controller.suivre("D-9999", "K7M2-9QXA"));
    }

    @Test
    void codeSuiviInsensibleALaCasse() {
        Dossier d = dossier("K7M2-9QXA");
        when(dossierService.findByReference("D-0050")).thenReturn(d);
        when(circuitOperationService.lireHistorique(d.getId())).thenReturn(List.of());

        ResponseEntity<DossierSuiviPublicDto> resp = controller.suivre("D-0050", "k7m2-9qxa");

        assertEquals(200, resp.getStatusCode().value());
        assertNotNull(resp.getBody());
        assertNull(resp.getBody().getDerniereDecision());
    }

    @Test
    void historiqueVidePasDeDerniereDecision() {
        Dossier d = dossier("K7M2-9QXA");
        when(dossierService.findByReference("D-0050")).thenReturn(d);
        when(circuitOperationService.lireHistorique(d.getId())).thenReturn(List.of());

        ResponseEntity<DossierSuiviPublicDto> resp = controller.suivre("D-0050", "K7M2-9QXA");

        DossierSuiviPublicDto dto = resp.getBody();
        assertNotNull(dto);
        assertNull(dto.getDerniereDecision());
        assertNull(dto.getDernierCommentaire());
    }

    @Test
    void codeSuiviNullDansDossierLeve404() {
        Dossier d = dossier(null);
        when(dossierService.findByReference("D-0050")).thenReturn(d);

        assertThrows(RessourceIntrouvableException.class,
                () -> controller.suivre("D-0050", "K7M2-9QXA"));
    }
}
