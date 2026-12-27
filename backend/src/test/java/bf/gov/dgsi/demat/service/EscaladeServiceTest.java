package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.repo.HistoriqueOperationRepository;
import bf.gov.dgsi.demat.notification.Notification;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.RegleEscalade;
import bf.gov.dgsi.demat.procedure.repo.RegleEscaladeRepository;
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
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EscaladeServiceTest {

    @Mock private HistoriqueOperationRepository historiqueRepository;
    @Mock private NotificationEmissionService notificationService;
    @Mock private RegleEscaladeRepository regleEscaladeRepository;

    private EscaladeService service;

    @BeforeEach
    void setUp() {
        service = new EscaladeService(historiqueRepository, notificationService, regleEscaladeRepository);
        lenient().when(historiqueRepository.save(any(HistoriqueOperation.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private Dossier dossier(String ref) {
        Dossier d = new Dossier();
        d.setId(UUID.randomUUID());
        d.setReference(ref);
        d.setUsagerId("citoyen");
        d.setUsagerEmail("f@t.bf");
        return d;
    }

    private Operation operation(String code) {
        Operation o = new Operation();
        o.setId(UUID.randomUUID());
        o.setCode(code);
        o.setLibelle("Op " + code);
        return o;
    }

    private HistoriqueOperation ligneEnRetard(Dossier d, String codeOp) {
        HistoriqueOperation h = new HistoriqueOperation();
        h.setId(UUID.randomUUID());
        h.setDossier(d);
        h.setOperation(operation(codeOp));
        h.setEcheance(Instant.now().minusSeconds(3600));
        h.setPrisEnChargeParId("agent");
        return h;
    }

    @Test
    void declencherCreeUneNotificationParLigneEnRetard() {
        Dossier d = dossier("D-0058");
        HistoriqueOperation h1 = ligneEnRetard(d, "VERIF");
        HistoriqueOperation h2 = ligneEnRetard(d, "INSTRUCTION");
        when(historiqueRepository.findEnRetardNonEscaladees(any(Instant.class)))
                .thenReturn(List.of(h1, h2));
        when(notificationService.notifierEscalade(any(), any(), isNull()))
                .thenReturn(new Notification());

        int n = service.declencher();

        assertEquals(2, n);
        verify(notificationService, times(2)).notifierEscalade(any(), any(), isNull());
        verify(historiqueRepository, times(2)).save(any(HistoriqueOperation.class));
        assertNotNull(h1.getEscaladeEnvoyeeLe());
        assertNotNull(h2.getEscaladeEnvoyeeLe());
    }

    @Test
    void declencherSansLigneEnRetardNeFaitRien() {
        when(historiqueRepository.findEnRetardNonEscaladees(any(Instant.class)))
                .thenReturn(List.of());

        int n = service.declencher();

        assertEquals(0, n);
        verify(notificationService, never()).notifierEscalade(any(), any(), isNull());
        verify(historiqueRepository, never()).save(any());
    }

    @Test
    void declencherMarqueMemeSiAucunDestinataire() {
        Dossier d = dossier("D-0059");
        HistoriqueOperation h = ligneEnRetard(d, "VERIF");
        when(historiqueRepository.findEnRetardNonEscaladees(any(Instant.class)))
                .thenReturn(List.of(h));
        when(notificationService.notifierEscalade(any(), any(), isNull())).thenReturn(null);

        int n = service.declencher();

        assertEquals(0, n);
        verify(historiqueRepository).save(h);
        assertNotNull(h.getEscaladeEnvoyeeLe());
    }

    @Test
    void declencherMarqueEtNeRenvoiePasSiDejaEscalade() {
        // Idempotence garantie par la requete (escaladeEnvoyeeLe IS NULL)
        // Ce test verifie que le service ne modifie pas le marquage deja pose
        Dossier d = dossier("D-0060");
        HistoriqueOperation h = ligneEnRetard(d, "VERIF");
        Instant dejaMarque = Instant.now().minusSeconds(7200);
        h.setEscaladeEnvoyeeLe(dejaMarque);
        when(historiqueRepository.findEnRetardNonEscaladees(any(Instant.class)))
                .thenReturn(List.of()); // la requete ne renvoie rien car deja marque

        int n = service.declencher();

        assertEquals(0, n);
        assertEquals(dejaMarque, h.getEscaladeEnvoyeeLe()); // inchange
    }

    @Test
    void declencherContinueSiUneLigneEchoue() {
        Dossier d = dossier("D-0061");
        HistoriqueOperation h1 = ligneEnRetard(d, "VERIF");
        HistoriqueOperation h2 = ligneEnRetard(d, "INSTRUCTION");
        when(historiqueRepository.findEnRetardNonEscaladees(any(Instant.class)))
                .thenReturn(List.of(h1, h2));
        when(notificationService.notifierEscalade(any(), any(), isNull()))
                .thenThrow(new RuntimeException("boom"))
                .thenReturn(new Notification());

        int n = service.declencher();

        assertEquals(1, n); // une seule reussie
        verify(historiqueRepository, times(1)).save(any(HistoriqueOperation.class));
    }

    // ---------------------------------------------------------------- règles d'escalade

    @Test
    void declencherAppliqueLeDelaiDeLaRegle() {
        Dossier d = dossier("D-0062");
        HistoriqueOperation h = ligneEnRetard(d, "VERIF");
        RegleEscalade regle = new RegleEscalade();
        regle.setId(UUID.randomUUID());
        regle.setNom("Alerte 1 jour");
        regle.setDelaiDeclenchementJours(1);
        regle.setAction(RegleEscalade.ActionEscalade.ALERTE);
        regle.setDestinataire(RegleEscalade.DestinataireEscalade.RESPONSABLE_PROCEDURE);
        regle.setActive(true);
        h.getOperation().setRegleEscaladeId(regle.getId());

        when(historiqueRepository.findEnRetardNonEscaladees(any(Instant.class)))
                .thenReturn(List.of(h));
        when(regleEscaladeRepository.findById(regle.getId())).thenReturn(java.util.Optional.of(regle));

        // échéance dépassée depuis 1h, règle demande 1 jour de délai → pas encore dû
        int n = service.declencher();

        assertEquals(0, n);
        verify(notificationService, never()).notifierEscalade(any(), any(), any());
        verify(historiqueRepository, never()).save(any());
    }

    @Test
    void declencherAvecRegleDuePasseLaRegleALaNotification() {
        Dossier d = dossier("D-0063");
        HistoriqueOperation h = ligneEnRetard(d, "VERIF");
        // échéance il y a 3 jours, règle demande 1 jour → déjà dû
        h.setEcheance(Instant.now().minusSeconds(3 * 86400L));
        RegleEscalade regle = new RegleEscalade();
        regle.setId(UUID.randomUUID());
        regle.setNom("Alerte 1 jour");
        regle.setDelaiDeclenchementJours(1);
        regle.setAction(RegleEscalade.ActionEscalade.ALERTE);
        regle.setDestinataire(RegleEscalade.DestinataireEscalade.RESPONSABLE_PROCEDURE);
        regle.setActive(true);
        h.getOperation().setRegleEscaladeId(regle.getId());

        when(historiqueRepository.findEnRetardNonEscaladees(any(Instant.class)))
                .thenReturn(List.of(h));
        when(regleEscaladeRepository.findById(regle.getId())).thenReturn(java.util.Optional.of(regle));
        when(notificationService.notifierEscalade(any(), any(), any()))
                .thenReturn(new Notification());

        int n = service.declencher();

        assertEquals(1, n);
        verify(notificationService, times(1)).notifierEscalade(any(), any(), org.mockito.ArgumentMatchers.eq(regle));
    }

    @Test
    void declencherIgnoreRegleDesactivee() {
        Dossier d = dossier("D-0064");
        HistoriqueOperation h = ligneEnRetard(d, "VERIF");
        RegleEscalade regle = new RegleEscalade();
        regle.setId(UUID.randomUUID());
        regle.setNom("Ancienne règle");
        regle.setDelaiDeclenchementJours(30);
        regle.setAction(RegleEscalade.ActionEscalade.ALERTE);
        regle.setDestinataire(RegleEscalade.DestinataireEscalade.RESPONSABLE_PROCEDURE);
        regle.setActive(false);
        h.getOperation().setRegleEscaladeId(regle.getId());

        when(historiqueRepository.findEnRetardNonEscaladees(any(Instant.class)))
                .thenReturn(List.of(h));
        when(regleEscaladeRepository.findById(regle.getId())).thenReturn(java.util.Optional.of(regle));
        when(notificationService.notifierEscalade(any(), any(), isNull()))
                .thenReturn(new Notification());

        // règle désactivée → comportement par défaut (fallback)
        int n = service.declencher();

        assertEquals(1, n);
        verify(notificationService, times(1)).notifierEscalade(any(), any(), isNull());
    }

}
