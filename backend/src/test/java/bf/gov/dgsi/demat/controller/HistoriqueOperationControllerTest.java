package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dossier.DecisionOperation;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dto.HistoriqueOperationDto;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.security.ContexteUtilisateurService;
import bf.gov.dgsi.demat.service.CircuitOperationService;
import bf.gov.dgsi.demat.service.DossierService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HistoriqueOperationControllerTest {

    @Mock private CircuitOperationService circuitOperationService;
    @Mock private DossierService dossierService;
    @Mock private ContexteUtilisateurService securite;
    @Mock private Authentication authentication;

    private HistoriqueOperationController controller;

    @BeforeEach
    void setUp() {
        controller = new HistoriqueOperationController(circuitOperationService, dossierService, securite);
    }

    private Dossier dossier() {
        Dossier d = new Dossier();
        d.setId(UUID.randomUUID());
        d.setReference("D-0050");
        return d;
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
    void listerRetourneLHistoriqueFormate() {
        Dossier d = dossier();
        HistoriqueOperation h1 = new HistoriqueOperation();
        h1.setId(UUID.randomUUID());
        h1.setDossier(d);
        h1.setOperation(operation(0, "DEPOT"));
        h1.setNumeroOrdre(0);
        h1.setArrivee(Instant.parse("2026-12-14T10:00:00Z"));
        h1.setDecision(DecisionOperation.VALIDE);
        h1.setDateDecision(Instant.parse("2026-12-14T10:00:01Z"));
        h1.setCourante(false);

        HistoriqueOperation h2 = new HistoriqueOperation();
        h2.setId(UUID.randomUUID());
        h2.setDossier(d);
        h2.setOperation(operation(1, "VERIFICATION"));
        h2.setNumeroOrdre(1);
        h2.setArrivee(Instant.parse("2026-12-14T10:00:02Z"));
        h2.setCourante(true);

        when(dossierService.findByReference("D-0050")).thenReturn(d);
        when(circuitOperationService.lireHistorique(d.getId())).thenReturn(List.of(h1, h2));

        ResponseEntity<List<HistoriqueOperationDto>> resp = controller.lister("D-0050", authentication);

        assertEquals(200, resp.getStatusCode().value());
        List<HistoriqueOperationDto> dtos = resp.getBody();
        assertNotNull(dtos);
        assertEquals(2, dtos.size());
        assertEquals("DEPOT", dtos.get(0).getOperationCode());
        assertEquals("VALIDE", dtos.get(0).getDecision());
        assertFalse(dtos.get(0).getCourante());
        assertEquals("VERIFICATION", dtos.get(1).getOperationCode());
        assertTrue(dtos.get(1).getCourante());
        assertNull(dtos.get(1).getDecision());
    }

    @Test
    void dossierIntrouvableLeve404() {
        when(dossierService.findByReference("D-9999")).thenReturn(null);

        assertThrows(RessourceIntrouvableException.class,
                () -> controller.lister("D-9999", authentication));
    }

    @Test
    void accesRefuseLaisseRemonterLAccessDeniedException() {
        Dossier d = dossier();
        when(dossierService.findByReference("D-0050")).thenReturn(d);
        doThrow(new AccessDeniedException("refus"))
                .when(securite).exigerAccesDossier(any(), any());

        assertThrows(AccessDeniedException.class,
                () -> controller.lister("D-0050", authentication));
    }

    @Test
    void historiqueVideRetourneListeVide() {
        Dossier d = dossier();
        when(dossierService.findByReference("D-0050")).thenReturn(d);
        when(circuitOperationService.lireHistorique(d.getId())).thenReturn(List.of());

        ResponseEntity<List<HistoriqueOperationDto>> resp = controller.lister("D-0050", authentication);

        assertEquals(200, resp.getStatusCode().value());
        assertNotNull(resp.getBody());
        assertTrue(resp.getBody().isEmpty());
    }
}
