package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.repo.HistoriqueOperationRepository;
import bf.gov.dgsi.demat.dto.LigneFileAttenteDto;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileAttenteServiceTest {

    @Mock private HistoriqueOperationRepository historiqueRepository;

    private FileAttenteService service;

    @BeforeEach
    void setUp() {
        service = new FileAttenteService(historiqueRepository);
    }

    private HistoriqueOperation ligne(String refDossier, String opCode, Instant echeance,
                                       String prisEnChargeParId) {
        Procedure p = new Procedure();
        p.setCode("CASIER_JUD");
        ProcedureVersion v = new ProcedureVersion();
        v.setId(UUID.randomUUID());
        v.setProcedure(p);
        Operation op = new Operation();
        op.setId(UUID.randomUUID());
        op.setCode(opCode);
        op.setLibelle("Opération " + opCode);
        op.setOrdre(2);
        op.setProcedureVersion(v);
        Dossier d = new Dossier();
        d.setId(UUID.randomUUID());
        d.setReference(refDossier);
        d.setUsagerNom("Fatimata Ilboudo");
        HistoriqueOperation h = new HistoriqueOperation();
        h.setId(UUID.randomUUID());
        h.setDossier(d);
        h.setOperation(op);
        h.setArrivee(Instant.now().minus(1, ChronoUnit.DAYS));
        h.setEcheance(echeance);
        h.setPrisEnChargeParId(prisEnChargeParId);
        h.setPrisEnChargeParNom(prisEnChargeParId != null ? "Awa Traoré" : null);
        h.setCourante(true);
        return h;
    }

    @Test
    void listerRetourneLesLignesDeLAgent() {
        UUID agentUuid = UUID.randomUUID();
        HistoriqueOperation h = ligne("D-0042", "VERIF",
                Instant.now().plus(2, ChronoUnit.DAYS), null);
        when(historiqueRepository.findEnAttentePourAgent(eq(agentUuid.toString()), eq(agentUuid)))
                .thenReturn(List.of(h));

        List<LigneFileAttenteDto> lignes = service.listerEnAttente(agentUuid.toString());

        assertEquals(1, lignes.size());
        LigneFileAttenteDto l = lignes.get(0);
        assertEquals("D-0042", l.dossierReference());
        assertEquals("VERIF", l.operationCode());
        assertEquals("CASIER_JUD", l.procedureCode());
        assertEquals("Fatimata Ilboudo", l.usagerNom());
    }

    @Test
    void delaiRestantEstCalculeEnJours() {
        UUID agentUuid = UUID.randomUUID();
        Instant echeance = Instant.now().plus(2, ChronoUnit.DAYS).plus(12, ChronoUnit.HOURS);
        HistoriqueOperation h = ligne("D-0042", "VERIF", echeance, null);
        when(historiqueRepository.findEnAttentePourAgent(eq(agentUuid.toString()), eq(agentUuid)))
                .thenReturn(List.of(h));

        List<LigneFileAttenteDto> lignes = service.listerEnAttente(agentUuid.toString());

        assertNotNull(lignes.get(0).delaiRestantJours());
        // 2 jours + 12h restants → 2 jours entiers
        assertEquals(2L, lignes.get(0).delaiRestantJours());
    }

    @Test
    void delaiRestantNegatifSiEnRetard() {
        UUID agentUuid = UUID.randomUUID();
        Instant echeance = Instant.now().minus(3, ChronoUnit.DAYS).minus(6, ChronoUnit.HOURS);
        HistoriqueOperation h = ligne("D-0042", "VERIF", echeance, null);
        when(historiqueRepository.findEnAttentePourAgent(eq(agentUuid.toString()), eq(agentUuid)))
                .thenReturn(List.of(h));

        List<LigneFileAttenteDto> lignes = service.listerEnAttente(agentUuid.toString());

        assertNotNull(lignes.get(0).delaiRestantJours());
        assertTrue(lignes.get(0).delaiRestantJours() < 0);
    }

    @Test
    void delaiRestantNullSiPasDEcheance() {
        UUID agentUuid = UUID.randomUUID();
        HistoriqueOperation h = ligne("D-0042", "DEPOT", null, null);
        when(historiqueRepository.findEnAttentePourAgent(eq(agentUuid.toString()), eq(agentUuid)))
                .thenReturn(List.of(h));

        List<LigneFileAttenteDto> lignes = service.listerEnAttente(agentUuid.toString());

        assertNull(lignes.get(0).delaiRestantJours());
    }

    @Test
    void subNonUuidPasseAgentUuidNull() {
        when(historiqueRepository.findEnAttentePourAgent(eq("user-42"), eq(null)))
                .thenReturn(List.of());

        List<LigneFileAttenteDto> lignes = service.listerEnAttente("user-42");

        assertTrue(lignes.isEmpty());
        verify(historiqueRepository).findEnAttentePourAgent(eq("user-42"), eq(null));
    }

    @Test
    void subVidePasseAgentUuidNullEtAgentIdVide() {
        when(historiqueRepository.findEnAttentePourAgent(any(), any())).thenReturn(List.of());

        assertTrue(service.listerEnAttente("").isEmpty());
    }
}
