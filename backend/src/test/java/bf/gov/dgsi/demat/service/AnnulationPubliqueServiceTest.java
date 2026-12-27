package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnnulationPubliqueServiceTest {

    @Mock private DossierRepository dossierRepository;
    @Mock private DossierService dossierService;

    private AnnulationPubliqueService service;

    @BeforeEach
    void setUp() {
        service = new AnnulationPubliqueService(dossierRepository, dossierService);
        lenient().when(dossierService.transitionnerEtat(
                        any(Dossier.class), any(StatutDossier.class), any(), any(AuteurInfo.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private Dossier dossier(StatutDossier statut, String codeSuivi) {
        Dossier d = new Dossier();
        d.setId(UUID.randomUUID());
        d.setReference("D-0054");
        d.setCodeSuivi(codeSuivi);
        d.setUsagerId("citoyen");
        d.setStatut(statut);
        return d;
    }

    @Test
    void annulerSurSoumisReussit() {
        Dossier d = dossier(StatutDossier.SOUMIS, "NTY5-D7CG");
        when(dossierRepository.findByReference("D-0054")).thenReturn(d);

        service.annuler("D-0054", "NTY5-D7CG", null);

        verify(dossierService).transitionnerEtat(
                eq(d), eq(StatutDossier.ANNULE), any(), any(AuteurInfo.class));
    }

    @Test
    void annulerSurEnAttenteReussitAvecMotif() {
        Dossier d = dossier(StatutDossier.EN_ATTENTE_COMPLEMENT, "NTY5-D7CG");
        when(dossierRepository.findByReference("D-0054")).thenReturn(d);

        service.annuler("D-0054", "NTY5-D7CG", "Plus besoin");

        verify(dossierService).transitionnerEtat(
                eq(d), eq(StatutDossier.ANNULE), eq("Plus besoin"), any(AuteurInfo.class));
    }

    @Test
    void codeSuiviInvalideLeve404() {
        Dossier d = dossier(StatutDossier.SOUMIS, "NTY5-D7CG");
        when(dossierRepository.findByReference("D-0054")).thenReturn(d);

        assertThrows(RessourceIntrouvableException.class,
                () -> service.annuler("D-0054", "MAUVAIS", null));
        verify(dossierService, never()).transitionnerEtat(any(), any(StatutDossier.class), any(), any());
    }

    @Test
    void dossierIntrouvableLeve404() {
        when(dossierRepository.findByReference("D-0054")).thenReturn(null);

        assertThrows(RessourceIntrouvableException.class,
                () -> service.annuler("D-0054", "NTY5-D7CG", null));
    }

    @Test
    void codeSuiviNullDansDossierLeve404() {
        Dossier d = dossier(StatutDossier.SOUMIS, null);
        when(dossierRepository.findByReference("D-0054")).thenReturn(d);

        assertThrows(RessourceIntrouvableException.class,
                () -> service.annuler("D-0054", "NTY5-D7CG", null));
    }

    @Test
    void statutEnCoursRefuseLeve409() {
        Dossier d = dossier(StatutDossier.EN_COURS, "NTY5-D7CG");
        when(dossierRepository.findByReference("D-0054")).thenReturn(d);

        ConflitException ex = assertThrows(ConflitException.class,
                () -> service.annuler("D-0054", "NTY5-D7CG", null));
        assertTrue(ex.getMessage().contains("EN_COURS"));
        verify(dossierService, never()).transitionnerEtat(any(), any(StatutDossier.class), any(), any());
    }

    @Test
    void statutAccepteRefuseLeve409() {
        Dossier d = dossier(StatutDossier.ACCEPTE, "NTY5-D7CG");
        when(dossierRepository.findByReference("D-0054")).thenReturn(d);

        assertThrows(ConflitException.class,
                () -> service.annuler("D-0054", "NTY5-D7CG", null));
    }

    @Test
    void codeSuiviInsensibleALaCasse() {
        Dossier d = dossier(StatutDossier.SOUMIS, "NTY5-D7CG");
        when(dossierRepository.findByReference("D-0054")).thenReturn(d);

        service.annuler("D-0054", "nty5-d7cg", null);

        verify(dossierService).transitionnerEtat(
                eq(d), eq(StatutDossier.ANNULE), any(), any(AuteurInfo.class));
    }

    @Test
    void validationsEntree() {
        assertThrows(IllegalArgumentException.class,
                () -> service.annuler(null, "NTY5-D7CG", null));
        assertThrows(IllegalArgumentException.class,
                () -> service.annuler(" ", "NTY5-D7CG", null));
        assertThrows(IllegalArgumentException.class,
                () -> service.annuler("D-0054", null, null));
        assertThrows(IllegalArgumentException.class,
                () -> service.annuler("D-0054", "  ", null));
        verify(dossierService, never()).transitionnerEtat(any(), any(StatutDossier.class), any(), any());
    }
}
