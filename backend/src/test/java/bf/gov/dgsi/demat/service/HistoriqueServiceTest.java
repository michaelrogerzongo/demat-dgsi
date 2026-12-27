package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueEtat;
import bf.gov.dgsi.demat.dossier.repo.HistoriqueEtatRepository;
import bf.gov.dgsi.demat.procedure.Operation;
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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HistoriqueServiceTest {

    @Mock
    private HistoriqueEtatRepository repository;
    @Mock
    private Dossier dossier;
    @Mock
    private Operation operation;

    private HistoriqueService service;

    private final AuteurInfo agent =
            new AuteurInfo("agent1", "Awa Traoré", "AGENT", "10.0.0.1", "JUnit");

    @BeforeEach
    void setUp() {
        service = new HistoriqueService(repository);
        lenient().when(repository.save(any(HistoriqueEtat.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private HistoriqueEtat entree(String nouveauStatut) {
        HistoriqueEtat h = new HistoriqueEtat();
        h.setNouveauStatut(nouveauStatut);
        return h;
    }

    @Test
    void enregistreToutesLesInformationsDeLaTransition() {
        service.enregistrerTransition(dossier, operation, "BROUILLON", "EN_COURS",
                "  Dépôt initial ", agent, "{\"source\":\"web\"}");

        ArgumentCaptor<HistoriqueEtat> captor = ArgumentCaptor.forClass(HistoriqueEtat.class);
        verify(repository).save(captor.capture());
        HistoriqueEtat h = captor.getValue();

        assertSame(dossier, h.getDossier());
        assertSame(operation, h.getOperation());
        assertEquals("BROUILLON", h.getAncienStatut());
        assertEquals("EN_COURS", h.getNouveauStatut());
        assertEquals("Dépôt initial", h.getCommentaire());
        assertEquals("{\"source\":\"web\"}", h.getMetadonneesJson());
        assertEquals("agent1", h.getAuteurId());
        assertEquals("Awa Traoré", h.getAuteurNom());
        assertEquals("AGENT", h.getAuteurType());
        assertEquals("10.0.0.1", h.getIpAdresse());
        assertEquals("JUnit", h.getUserAgent());
    }

    @Test
    void premiereEntreeSansAncienStatutEstAcceptee() {
        HistoriqueEtat h = service.enregistrerTransition(
                dossier, null, "BROUILLON", "Création", AuteurInfo.of("usager1", "USAGER"));

        assertNull(h.getAncienStatut());
        assertEquals("BROUILLON", h.getNouveauStatut());
        assertEquals("USAGER", h.getAuteurType());
        assertNull(h.getOperation());
    }

    @Test
    void refuseUneTransitionQuiNeChangePasLeStatut() {
        assertThrows(IllegalArgumentException.class, () ->
                service.enregistrerTransition(dossier, "EN_COURS", "EN_COURS", null, agent));
        verify(repository, never()).save(any());
    }

    @Test
    void refuseUnAuteurAbsentOuSansIdentifiant() {
        assertThrows(IllegalArgumentException.class, () ->
                service.enregistrerTransition(dossier, "A", "B", null, null));
        assertThrows(IllegalArgumentException.class, () ->
                service.enregistrerTransition(dossier, "A", "B", null, AuteurInfo.of("  ", "AGENT")));
        assertThrows(IllegalArgumentException.class, () ->
                service.enregistrerTransition(dossier, "A", "B", null, AuteurInfo.of("agent1", " ")));
        verify(repository, never()).save(any());
    }

    @Test
    void refuseUnDossierNulOuUnNouveauStatutVide() {
        assertThrows(IllegalArgumentException.class, () ->
                service.enregistrerTransition(null, "A", "B", null, agent));
        assertThrows(IllegalArgumentException.class, () ->
                service.enregistrerTransition(dossier, "A", "  ", null, agent));
        verify(repository, never()).save(any());
    }

    @Test
    void refuseUnStatutTropLong() {
        String trop = "X".repeat(31);
        assertThrows(IllegalArgumentException.class, () ->
                service.enregistrerTransition(dossier, "A", trop, null, agent));
    }

    @Test
    void dernierEtatRetourneLaTransitionLaPlusRecente() {
        UUID id = UUID.randomUUID();
        HistoriqueEtat recent = entree("CLOTURE");
        HistoriqueEtat ancien = entree("EN_COURS");
        when(repository.findByDossierIdOrderByDateTransitionDesc(id))
                .thenReturn(List.of(recent, ancien));

        Optional<HistoriqueEtat> resultat = service.dernierEtat(id);

        assertTrue(resultat.isPresent());
        assertSame(recent, resultat.get());
    }

    @Test
    void dernierEtatEstVideSansHistorique() {
        UUID id = UUID.randomUUID();
        when(repository.findByDossierIdOrderByDateTransitionDesc(id)).thenReturn(List.of());

        assertTrue(service.dernierEtat(id).isEmpty());
    }

    @Test
    void consulterChronologiqueInverseLOrdreDuRepository() {
        UUID id = UUID.randomUUID();
        HistoriqueEtat recent = entree("CLOTURE");
        HistoriqueEtat ancien = entree("EN_COURS");
        when(repository.findByDossierIdOrderByDateTransitionDesc(id))
                .thenReturn(List.of(recent, ancien));

        List<HistoriqueEtat> chrono = service.consulterChronologique(id);

        assertEquals(List.of(ancien, recent), chrono);
    }
}
