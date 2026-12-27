package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.Observation;
import bf.gov.dgsi.demat.dossier.repo.ObservationRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ObservationServiceTest {

    @Mock private ObservationRepository repository;

    private ObservationService service;

    private final AuteurInfo agent = AuteurInfo.of("awa", "AGENT");
    private final AuteurInfo usager = AuteurInfo.of("citoyen1", "USAGER");

    @BeforeEach
    void setUp() {
        service = new ObservationService(repository);
        lenient().when(repository.save(any(Observation.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private Dossier dossier() {
        Dossier d = new Dossier();
        d.setId(UUID.randomUUID());
        d.setReference("D-0042");
        return d;
    }

    @Test
    void ajouterPersisteUneObservationAvecLAuteur() {
        Dossier d = dossier();

        Observation o = service.ajouter(d, "Acte de naissance illisible.", agent);

        ArgumentCaptor<Observation> captor = ArgumentCaptor.forClass(Observation.class);
        verify(repository).save(captor.capture());
        Observation saved = captor.getValue();
        assertSame(d, saved.getDossier());
        assertEquals("awa", saved.getAuteurId());
        assertEquals("AGENT", saved.getAuteurType());
        assertEquals("Acte de naissance illisible.", saved.getContenu());
    }

    @Test
    void ajouterTrimeLeContenu() {
        Dossier d = dossier();

        service.ajouter(d, "  Note avec espaces  ", agent);

        ArgumentCaptor<Observation> captor = ArgumentCaptor.forClass(Observation.class);
        verify(repository).save(captor.capture());
        assertEquals("Note avec espaces", captor.getValue().getContenu());
    }

    @Test
    void ajouterRefuseUnContenuVide() {
        Dossier d = dossier();

        assertThrows(IllegalArgumentException.class, () -> service.ajouter(d, null, agent));
        assertThrows(IllegalArgumentException.class, () -> service.ajouter(d, "", agent));
        assertThrows(IllegalArgumentException.class, () -> service.ajouter(d, "   ", agent));
        verify(repository, never()).save(any());
    }

    @Test
    void ajouterRefuseUnContenuTropLong() {
        Dossier d = dossier();
        String trop = "x".repeat(4001);

        assertThrows(IllegalArgumentException.class, () -> service.ajouter(d, trop, agent));
        verify(repository, never()).save(any());
    }

    @Test
    void ajouterRefuseUnUsager() {
        Dossier d = dossier();

        assertThrows(IllegalStateException.class,
                () -> service.ajouter(d, "Test", usager));
        verify(repository, never()).save(any());
    }

    @Test
    void ajouterRefuseUnDossierNulOuUnAuteurNul() {
        Dossier d = dossier();

        assertThrows(IllegalArgumentException.class,
                () -> service.ajouter(null, "Test", agent));
        assertThrows(IllegalArgumentException.class,
                () -> service.ajouter(d, "Test", null));
        assertThrows(IllegalArgumentException.class,
                () -> service.ajouter(d, "Test", AuteurInfo.of("", "AGENT")));
    }

    @Test
    void listerRetourneLesObservationsDuDossier() {
        UUID dossierId = UUID.randomUUID();
        Observation a = new Observation();
        Observation b = new Observation();
        when(repository.findByDossierIdOrderByDateCreationAsc(dossierId))
                .thenReturn(List.of(a, b));

        List<Observation> resultat = service.lister(dossierId);

        assertEquals(List.of(a, b), resultat);
    }

    @Test
    void listerRefuseUnIdNul() {
        assertThrows(IllegalArgumentException.class, () -> service.lister(null));
    }
}
