package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.audit.Audit;
import bf.gov.dgsi.demat.audit.repo.AuditRepository;
import bf.gov.dgsi.demat.service.AuditService.AuditEvent;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    private AuditRepository repository;

    private AuditService service;

    private final UUID entiteId = UUID.randomUUID();
    private final AuteurInfo agent =
            new AuteurInfo("agent1", "Awa Traoré", "AGENT", "10.0.0.1", "JUnit");

    @BeforeEach
    void setUp() {
        service = new AuditService(repository);
        lenient().when(repository.save(any(Audit.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void enregistrerSuccesSauvegardeToutesLesInformations() {
        Audit a = service.enregistrerSucces("DOSSIER", entiteId, "TRANSITION_ETAT",
                "{\"statut\":\"A\"}", "{\"statut\":\"B\"}", agent);

        verify(repository).save(a);
        assertEquals("DOSSIER", a.getEntiteType());
        assertEquals(entiteId, a.getEntiteId());
        assertEquals("TRANSITION_ETAT", a.getAction());
        assertEquals("{\"statut\":\"A\"}", a.getAncienneValeurJson());
        assertEquals("{\"statut\":\"B\"}", a.getNouvelleValeurJson());
        assertEquals("agent1", a.getAuteurId());
        assertEquals("Awa Traoré", a.getAuteurNom());
        assertEquals("AGENT", a.getAuteurType());
        assertEquals("10.0.0.1", a.getIpAdresse());
        assertEquals("JUnit", a.getUserAgent());
        assertTrue(a.getSucces());
        assertNull(a.getMessageErreur());
    }

    @Test
    void enregistrerEchecMarqueLActionCommeEchouee() {
        Audit a = service.enregistrerEchec("DOSSIER", entiteId, "TRANSITION_ETAT",
                "Transition interdite", agent);

        assertFalse(a.getSucces());
        assertEquals("Transition interdite", a.getMessageErreur());
        assertNull(a.getAncienneValeurJson());
        assertNull(a.getNouvelleValeurJson());
    }

    @Test
    void enregistrerAccepteSessionEtCorrelation() {
        Audit a = service.enregistrer(new AuditEvent("ACTE", entiteId, "DELIVRANCE",
                null, null, agent, true, null, "sess-1", "corr-9"));

        assertEquals("sess-1", a.getSessionId());
        assertEquals("corr-9", a.getCorrelationId());
    }

    @Test
    void refuseUnTypeDEntiteVideOuTropLong() {
        assertThrows(IllegalArgumentException.class, () ->
                service.enregistrerSucces("  ", entiteId, "X", null, null, agent));
        assertThrows(IllegalArgumentException.class, () ->
                service.enregistrerSucces("T".repeat(51), entiteId, "X", null, null, agent));
        verify(repository, never()).save(any());
    }

    @Test
    void refuseUneEntiteSansIdentifiant() {
        assertThrows(IllegalArgumentException.class, () ->
                service.enregistrerSucces("DOSSIER", null, "X", null, null, agent));
        verify(repository, never()).save(any());
    }

    @Test
    void refuseUneActionVideOuTropLongue() {
        assertThrows(IllegalArgumentException.class, () ->
                service.enregistrerSucces("DOSSIER", entiteId, " ", null, null, agent));
        assertThrows(IllegalArgumentException.class, () ->
                service.enregistrerSucces("DOSSIER", entiteId, "A".repeat(31), null, null, agent));
        verify(repository, never()).save(any());
    }

    @Test
    void refuseUnAuteurAbsentOuInvalide() {
        assertThrows(IllegalArgumentException.class, () ->
                service.enregistrerSucces("DOSSIER", entiteId, "X", null, null, null));
        assertThrows(IllegalArgumentException.class, () ->
                service.enregistrerSucces("DOSSIER", entiteId, "X", null, null,
                        new AuteurInfo(" ", null, "AGENT", null, null)));
        assertThrows(IllegalArgumentException.class, () ->
                service.enregistrerSucces("DOSSIER", entiteId, "X", null, null,
                        new AuteurInfo("agent1", null, "T".repeat(21), null, null)));
        verify(repository, never()).save(any());
    }

    @Test
    void consulterParPeriodeRefuseDesBornesInvalides() {
        Instant t1 = Instant.parse("2026-01-01T00:00:00Z");
        Instant t2 = Instant.parse("2026-02-01T00:00:00Z");

        assertThrows(IllegalArgumentException.class, () -> service.consulterParPeriode(null, t2));
        assertThrows(IllegalArgumentException.class, () -> service.consulterParPeriode(t1, null));
        assertThrows(IllegalArgumentException.class, () -> service.consulterParPeriode(t2, t1));
    }

    @Test
    void consulterParPeriodeInterrogeLeRepository() {
        Instant t1 = Instant.parse("2026-01-01T00:00:00Z");
        Instant t2 = Instant.parse("2026-02-01T00:00:00Z");
        List<Audit> attendu = List.of(new Audit());
        when(repository.findByDateActionBetweenOrderByDateActionDesc(t1, t2)).thenReturn(attendu);

        assertSame(attendu, service.consulterParPeriode(t1, t2));
    }

    @Test
    void consulterParEntiteInterrogeLeRepositoryTrie() {
        List<Audit> attendu = List.of(new Audit(), new Audit());
        when(repository.findByEntiteTypeAndEntiteIdOrderByDateActionDesc("DOSSIER", entiteId))
                .thenReturn(attendu);

        assertSame(attendu, service.consulterParEntite("DOSSIER", entiteId));
    }

    @Test
    void jsonObjetEchappeLesChainesEtEcritNombresBooleensEtNull() {
        String json = AuditService.jsonObjet("a", "x\"y", "n", 3, "ok", true, "v", null);

        assertEquals("{\"a\":\"x\\\"y\",\"n\":3,\"ok\":true,\"v\":null}", json);
        assertEquals("{\"t\":\"l1\\nl2\\\\\\u0001\"}", AuditService.jsonObjet("t", "l1\nl2\\\u0001"));
    }

    @Test
    void jsonObjetGereLeCasVideEtRefuseLesParesIncompletes() {
        assertEquals("{}", AuditService.jsonObjet());
        assertThrows(IllegalArgumentException.class, () -> AuditService.jsonObjet("seule-cle"));
    }
}
