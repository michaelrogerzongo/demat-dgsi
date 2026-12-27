package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.security.HabilitationService;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.dossier.repo.HistoriqueOperationRepository;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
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
class PriseEnChargeServiceTest {

    @Mock private DossierRepository dossierRepository;
    @Mock private HistoriqueOperationRepository historiqueRepository;
    @Mock private CircuitOperationService circuitOperationService;
    @Mock private DossierService dossierService;
    @Mock private AuditService auditService;

    private PriseEnChargeService service;

    private final AuteurInfo agent =
            new AuteurInfo("awa", "Awa Traoré", "AGENT", "10.0.0.1", "JUnit");

    @Mock private HabilitationService habilitation;

    @BeforeEach
    void setUp() {
        service = new PriseEnChargeService(dossierRepository, historiqueRepository,
                circuitOperationService, dossierService, auditService, habilitation);
        lenient().when(historiqueRepository.save(any(HistoriqueOperation.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        lenient().when(dossierService.transitionnerEtat(
                        any(Dossier.class),
                        any(StatutDossier.class),
                        any(),
                        any(AuteurInfo.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private Dossier dossier(long revision, StatutDossier statut) {
        Dossier d = new Dossier();
        d.setId(UUID.randomUUID());
        d.setReference("D-0042");
        d.setRevision(revision);
        d.setStatut(statut);
        return d;
    }

    private HistoriqueOperation couranteLibre() {
        HistoriqueOperation h = new HistoriqueOperation();
        h.setCourante(true);
        return h;
    }

    @Test
    void priseEnChargeNominaleDepuisSoumis() {
        Dossier d = dossier(1L, StatutDossier.SOUMIS);
        HistoriqueOperation h = couranteLibre();
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.of(h));

        Dossier resultat = service.prendreEnCharge("D-0042", 1L, agent);

        assertSame(d, resultat);
        assertEquals("awa", h.getPrisEnChargeParId());
        assertEquals("Awa Traoré", h.getPrisEnChargeParNom());
        assertNotNull(h.getPrisEnChargeLe());
        verify(historiqueRepository).save(h);
        verify(dossierService).transitionnerEtat(
                eq(d), eq(StatutDossier.EN_COURS), isNull(), eq(agent));
        verify(auditService).enregistrerSucces(
                eq("DOSSIER"), any(), eq("PRISE_EN_CHARGE"),
                isNull(), contains("Awa Traoré"), eq(agent));
    }

    @Test
    void priseEnChargeDepuisEnCoursSansTransitionSupplementaire() {
        Dossier d = dossier(1L, StatutDossier.EN_COURS);
        HistoriqueOperation h = couranteLibre();
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.of(h));

        service.prendreEnCharge("D-0042", 1L, agent);

        verify(dossierService, never()).transitionnerEtat(
                any(Dossier.class), any(StatutDossier.class), any(), any(AuteurInfo.class));
    }

    @Test
    void revisionMismatchLeveUnConflitAvecLeNomDuDetenteur() {
        Dossier d = dossier(2L, StatutDossier.EN_COURS);
        d.setAgentInstructeurNom("Awa Traoré");
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);

        ConflitException ex = assertThrows(ConflitException.class,
                () -> service.prendreEnCharge("D-0042", 1L, agent));

        assertTrue(ex.getMessage().contains("Awa Traoré"));
        assertTrue(ex.getMessage().contains("révision"));
        verify(historiqueRepository, never()).save(any());
        verify(dossierService, never()).transitionnerEtat(
                any(Dossier.class), any(StatutDossier.class), any(), any(AuteurInfo.class));
    }

    @Test
    void revisionMismatchSansDetenteurIndiqueActualiser() {
        Dossier d = dossier(2L, StatutDossier.SOUMIS);
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.empty());

        ConflitException ex = assertThrows(ConflitException.class,
                () -> service.prendreEnCharge("D-0042", 1L, agent));

        assertTrue(ex.getMessage().contains("Actualisez"));
    }

    @Test
    void couranteDejaPriseLeveUnConflit() {
        Dossier d = dossier(1L, StatutDossier.EN_COURS);
        HistoriqueOperation h = couranteLibre();
        h.setPrisEnChargeParId("salimata");
        h.setPrisEnChargeParNom("Salimata Sawadogo");
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.of(h));

        ConflitException ex = assertThrows(ConflitException.class,
                () -> service.prendreEnCharge("D-0042", 1L, agent));

        assertTrue(ex.getMessage().contains("Salimata Sawadogo"));
        verify(historiqueRepository, never()).save(any());
    }

    @Test
    void aucuneCouranteLeveUneIllegalState() {
        Dossier d = dossier(1L, StatutDossier.SOUMIS);
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class,
                () -> service.prendreEnCharge("D-0042", 1L, agent));
    }

    @Test
    void dossierIntrouvableLeveUneRessourceIntrouvable() {
        when(dossierRepository.findByReference("D-9999")).thenReturn(null);

        assertThrows(RessourceIntrouvableException.class,
                () -> service.prendreEnCharge("D-9999", 1L, agent));
    }

    @Test
    void usagerNePeutPasPrendreEnCharge() {
        AuteurInfo usager = AuteurInfo.of("citoyen1", "USAGER");

        assertThrows(IllegalStateException.class,
                () -> service.prendreEnCharge("D-0042", 1L, usager));
        verify(dossierRepository, never()).findByReference(any());
    }

    @Test
    void validationsDEntree() {
        assertThrows(IllegalArgumentException.class,
                () -> service.prendreEnCharge(null, 1L, agent));
        assertThrows(IllegalArgumentException.class,
                () -> service.prendreEnCharge(" ", 1L, agent));
        assertThrows(IllegalArgumentException.class,
                () -> service.prendreEnCharge("D-0042", null, agent));
        assertThrows(IllegalArgumentException.class,
                () -> service.prendreEnCharge("D-0042", 1L, null));
        assertThrows(IllegalArgumentException.class,
                () -> service.prendreEnCharge("D-0042", 1L, AuteurInfo.of("", "AGENT")));
        verify(historiqueRepository, never()).save(any());
    }

    @Test
    void auditCaptureLesInformationsDeLAgent() {
        Dossier d = dossier(1L, StatutDossier.SOUMIS);
        HistoriqueOperation h = couranteLibre();
        when(dossierRepository.findByReference("D-0042")).thenReturn(d);
        when(circuitOperationService.lireCourante(d.getId())).thenReturn(Optional.of(h));

        service.prendreEnCharge("D-0042", 1L, agent);

        ArgumentCaptor<String> nouvelle = ArgumentCaptor.forClass(String.class);
        verify(auditService).enregistrerSucces(
                eq("DOSSIER"), any(), eq("PRISE_EN_CHARGE"),
                isNull(), nouvelle.capture(), eq(agent));
        assertTrue(nouvelle.getValue().contains("\"agentId\":\"awa\""));
        assertTrue(nouvelle.getValue().contains("\"agentNom\":\"Awa Traoré\""));
    }
}
