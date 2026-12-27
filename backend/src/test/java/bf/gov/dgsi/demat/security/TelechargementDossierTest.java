package bf.gov.dgsi.demat.security;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TelechargementDossierTest {

    private final HabilitationService habilitation = mock(HabilitationService.class);
    private final ContexteUtilisateurService securite = new ContexteUtilisateurService(habilitation);

    private final ContexteUtilisateurService.Contexte proprietaire =
            new ContexteUtilisateurService.Contexte("citoyen-1", "citoyen", true, false, false, false);
    private final ContexteUtilisateurService.Contexte agent =
            new ContexteUtilisateurService.Contexte("agent-1", "agent", false, true, false, false);

    private static Dossier dossier(StatutDossier statut) {
        Dossier d = new Dossier();
        d.setUsagerId("citoyen-1");
        d.setStatut(statut);
        return d;
    }

    @Test
    void dossierRefuseResteLisibleMaisSansTelechargement() {
        when(habilitation.peutLire(any(), eq("agent-1"))).thenReturn(true);
        Dossier refuse = dossier(StatutDossier.REFUSE);

        assertDoesNotThrow(() -> securite.exigerAccesDossier(refuse, proprietaire));
        assertThrows(AccessDeniedException.class, () -> securite.exigerTelechargement(refuse, proprietaire));
        assertThrows(AccessDeniedException.class, () -> securite.exigerTelechargement(refuse, agent));
    }

    @ParameterizedTest
    @EnumSource(value = StatutDossier.class, names = "REFUSE", mode = EnumSource.Mode.EXCLUDE)
    void autresStatutsAutorisesPourLeProprietaireSeulement(StatutDossier statut) {
        var autre = new ContexteUtilisateurService.Contexte("citoyen-2", "autre", true, false, false, false);

        assertDoesNotThrow(() -> securite.exigerTelechargement(dossier(statut), proprietaire));
        assertThrows(AccessDeniedException.class, () -> securite.exigerTelechargement(dossier(statut), autre));
    }
}
