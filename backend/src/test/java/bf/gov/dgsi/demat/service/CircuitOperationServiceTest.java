package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.DecisionOperation;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.dossier.repo.HistoriqueOperationRepository;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
class CircuitOperationServiceTest {

    @Mock private HistoriqueOperationRepository historiqueRepository;
    @Mock private DossierRepository dossierRepository;

    private CircuitOperationService service;

    private final AuteurInfo agent = AuteurInfo.of("agent1", "AGENT");

    @BeforeEach
    void setUp() {
        service = new CircuitOperationService(historiqueRepository, dossierRepository);
        lenient().when(historiqueRepository.save(any(HistoriqueOperation.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        lenient().when(dossierRepository.save(any(Dossier.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private Dossier dossier() {
        Dossier d = new Dossier();
        d.setId(UUID.randomUUID());
        return d;
    }

    private Operation operation(int ordre, Integer delaiJours) {
        Operation o = new Operation();
        o.setId(UUID.randomUUID());
        o.setCode("OP" + ordre);
        o.setLibelle("Opération " + ordre);
        o.setOrdre(ordre);
        o.setDelaiJours(delaiJours);
        return o;
    }

    @Test
    void ouvrirCreeUneLigneCouranteAvecEcheance() {
        Dossier d = dossier();
        Operation o = operation(2, 3);

        HistoriqueOperation ligne = service.ouvrir(d, o, agent);

        assertNotNull(ligne);
        assertTrue(ligne.getCourante());
        assertNull(ligne.getDecision());
        assertNull(ligne.getDateDecision());
        assertEquals(2, ligne.getNumeroOrdre());
        assertEquals("agent1", ligne.getCreePar());
        assertNotNull(ligne.getArrivee());
        assertNotNull(ligne.getEcheance());
        long jours = ChronoUnit.DAYS.between(ligne.getArrivee(), ligne.getEcheance());
        assertEquals(3, jours);
    }

    @Test
    void ouvrirSansDelaiJourLaisseEcheanceNulle() {
        Dossier d = dossier();
        Operation o = operation(1, null);

        HistoriqueOperation ligne = service.ouvrir(d, o, agent);

        assertNull(ligne.getEcheance());
    }

    @Test
    void ouvrirRefuseSiUneCouranteExiste() {
        Dossier d = dossier();
        Operation o = operation(2, 3);
        HistoriqueOperation existante = new HistoriqueOperation();
        existante.setOperation(operation(1, 3));
        when(historiqueRepository.findFirstByDossierIdAndCouranteTrue(d.getId()))
                .thenReturn(Optional.of(existante));

        assertThrows(IllegalStateException.class, () -> service.ouvrir(d, o, agent));
        verify(historiqueRepository, never()).save(any(HistoriqueOperation.class));
    }

    @Test
    void ouvrirMetAJourLOperationCouranteDuDossier() {
        Dossier d = dossier();
        Operation o = operation(2, 3);

        service.ouvrir(d, o, agent);

        assertSame(o, d.getOperationCourante());
        assertNotNull(d.getDateDerniereModification());
        verify(dossierRepository).save(d);
    }

    @Test
    void ouvrirRefuseDossierNulOuOperationNulle() {
        Operation o = operation(2, 3);
        Dossier d = dossier();

        assertThrows(IllegalArgumentException.class, () -> service.ouvrir(null, o, agent));
        assertThrows(IllegalArgumentException.class, () -> service.ouvrir(d, null, agent));
        assertThrows(IllegalArgumentException.class, () -> service.ouvrir(d, o, null));
        verify(historiqueRepository, never()).save(any(HistoriqueOperation.class));
    }

    @Test
    void fermerCouranteSansLigneEchoue() {
        Dossier d = dossier();
        when(historiqueRepository.findFirstByDossierIdAndCouranteTrue(d.getId()))
                .thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class,
                () -> service.fermerCourante(d, DecisionOperation.VALIDE, null, agent));
        verify(historiqueRepository, never()).save(any(HistoriqueOperation.class));
    }

    @Test
    void fermerCouranteValideSansCommentaireEstAccepte() {
        Dossier d = dossier();
        HistoriqueOperation courante = new HistoriqueOperation();
        courante.setDossier(d);
        courante.setOperation(operation(2, 3));
        courante.setCourante(true);
        when(historiqueRepository.findFirstByDossierIdAndCouranteTrue(d.getId()))
                .thenReturn(Optional.of(courante));

        HistoriqueOperation resultat = service.fermerCourante(d, DecisionOperation.VALIDE, null, agent);

        assertEquals(DecisionOperation.VALIDE, resultat.getDecision());
        assertFalse(resultat.getCourante());
        assertNotNull(resultat.getDateDecision());
        assertEquals("agent1", resultat.getModifiePar());
    }

    @Test
    void fermerRefuseSansCommentaireEchoue() {
        Dossier d = dossier();
        HistoriqueOperation courante = new HistoriqueOperation();
        courante.setCourante(true);
        when(historiqueRepository.findFirstByDossierIdAndCouranteTrue(d.getId()))
                .thenReturn(Optional.of(courante));

        assertThrows(IllegalArgumentException.class,
                () -> service.fermerCourante(d, DecisionOperation.REFUSE, null, agent));
        assertThrows(IllegalArgumentException.class,
                () -> service.fermerCourante(d, DecisionOperation.REFUSE, "  ", agent));
    }

    @Test
    void fermerComplementSansCommentaireEchoue() {
        Dossier d = dossier();
        HistoriqueOperation courante = new HistoriqueOperation();
        courante.setCourante(true);
        when(historiqueRepository.findFirstByDossierIdAndCouranteTrue(d.getId()))
                .thenReturn(Optional.of(courante));

        assertThrows(IllegalArgumentException.class,
                () -> service.fermerCourante(d, DecisionOperation.COMPLEMENT_DEMANDE, null, agent));
    }

    @Test
    void fermerCouranteDejaFermeeEchoue() {
        Dossier d = dossier();
        HistoriqueOperation courante = new HistoriqueOperation();
        courante.setCourante(true);
        courante.setDecision(DecisionOperation.VALIDE);
        when(historiqueRepository.findFirstByDossierIdAndCouranteTrue(d.getId()))
                .thenReturn(Optional.of(courante));

        assertThrows(IllegalStateException.class,
                () -> service.fermerCourante(d, DecisionOperation.VALIDE, null, agent));
        verify(historiqueRepository, never()).save(any(HistoriqueOperation.class));
    }

    @Test
    void lireCouranteRetourneLaLigneSiPresente() {
        UUID dossierId = UUID.randomUUID();
        HistoriqueOperation ligne = new HistoriqueOperation();
        when(historiqueRepository.findFirstByDossierIdAndCouranteTrue(dossierId))
                .thenReturn(Optional.of(ligne));

        Optional<HistoriqueOperation> resultat = service.lireCourante(dossierId);

        assertTrue(resultat.isPresent());
        assertSame(ligne, resultat.get());
    }

    @Test
    void lireHistoriqueRetourneLaListeTriee() {
        UUID dossierId = UUID.randomUUID();
        HistoriqueOperation a = new HistoriqueOperation();
        HistoriqueOperation b = new HistoriqueOperation();
        when(historiqueRepository.findByDossierIdOrderByArriveeAsc(dossierId))
                .thenReturn(List.of(a, b));

        List<HistoriqueOperation> resultat = service.lireHistorique(dossierId);

        assertEquals(List.of(a, b), resultat);
    }
}
