package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.notification.Notification;
import bf.gov.dgsi.demat.notification.repo.NotificationRepository;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.RegleEscalade;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class NotificationEmissionServiceTest {

    @Mock private NotificationRepository repository;

    private NotificationEmissionService service;

    @BeforeEach
    void setUp() {
        service = new NotificationEmissionService(repository);
        lenient().when(repository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Utilisateur utilisateur(String nom, String email) {
        Utilisateur u = new Utilisateur();
        u.setId(UUID.randomUUID());
        u.setNom(nom);
        u.setEmail(email);
        return u;
    }

    private Dossier dossierWithResponsable(Utilisateur resp) {
        Procedure proc = new Procedure();
        proc.setId(UUID.randomUUID());
        proc.setCode("CASIER_JUD");
        proc.setResponsable(resp);
        ProcedureVersion v = new ProcedureVersion();
        v.setId(UUID.randomUUID());
        v.setProcedure(proc);
        Dossier d = new Dossier();
        d.setId(UUID.randomUUID());
        d.setReference("D-0042");
        d.setUsagerId("citoyen-1");
        d.setUsagerEmail("f@t.bf");
        d.setProcedureVersion(v);
        return d;
    }

    private HistoriqueOperation ligne(Dossier d, String prisEnChargeId) {
        Operation op = new Operation();
        op.setId(UUID.randomUUID());
        op.setCode("VERIF");
        op.setLibelle("Vérification");
        HistoriqueOperation h = new HistoriqueOperation();
        h.setId(UUID.randomUUID());
        h.setDossier(d);
        h.setOperation(op);
        h.setEcheance(Instant.now().minusSeconds(3600));
        h.setPrisEnChargeParId(prisEnChargeId);
        return h;
    }

    private RegleEscalade regle(RegleEscalade.DestinataireEscalade dest,
                                RegleEscalade.ActionEscalade action) {
        RegleEscalade r = new RegleEscalade();
        r.setId(UUID.randomUUID());
        r.setNom("Règle test");
        r.setDelaiDeclenchementJours(1);
        r.setAction(action);
        r.setDestinataire(dest);
        r.setActive(true);
        return r;
    }

    @Test
    void responsableProcedureResoluEstLeDestinataire() {
        Utilisateur resp = utilisateur("Awa Traoré", "awa@dgsi.bf");
        Dossier d = dossierWithResponsable(resp);
        HistoriqueOperation h = ligne(d, "agent-1");
        RegleEscalade r = regle(RegleEscalade.DestinataireEscalade.RESPONSABLE_PROCEDURE,
                RegleEscalade.ActionEscalade.ALERTE);

        Notification n = service.notifierEscalade(d, h, r);

        assertNotNull(n);
        assertEquals(resp.getId().toString(), n.getDestinataireId());
        assertEquals("awa@dgsi.bf", n.getDestinataireEmail());
        assertEquals(1, n.getPriorite().intValue());
    }

    @Test
    void responsableProcedureNullFallbackAgentEnCharge() {
        Dossier d = dossierWithResponsable(null);
        HistoriqueOperation h = ligne(d, "agent-1");
        RegleEscalade r = regle(RegleEscalade.DestinataireEscalade.RESPONSABLE_PROCEDURE,
                RegleEscalade.ActionEscalade.ALERTE);

        Notification n = service.notifierEscalade(d, h, r);

        assertNotNull(n);
        assertEquals("agent-1", n.getDestinataireId());
    }

    @Test
    void messageDeRetardEcritEnFrancaisAvecUneDateLisible() {
        Dossier d = dossierWithResponsable(null);
        HistoriqueOperation h = ligne(d, "agent-1");
        h.setEcheance(Instant.parse("2026-12-28T09:05:00Z"));

        Notification n = service.notifierEscalade(d, h, null);

        assertEquals("Le dossier " + d.getReference() + " est en retard sur l'opération VERIF (Vérification). "
                + "Échéance dépassée depuis le 28/12/2026 à 09:05.", n.getCorps());
    }

    @Test
    void sansRegleFallbackComportementHistorique() {
        Dossier d = dossierWithResponsable(null);
        HistoriqueOperation h = ligne(d, "agent-1");

        Notification n = service.notifierEscalade(d, h, null);

        assertNotNull(n);
        assertEquals("agent-1", n.getDestinataireId());
    }

    @Test
    void regleAdminOrganisationFallbackAgentEnCharge() {
        Dossier d = dossierWithResponsable(null);
        HistoriqueOperation h = ligne(d, "agent-1");
        RegleEscalade r = regle(RegleEscalade.DestinataireEscalade.ADMIN_ORGANISATION,
                RegleEscalade.ActionEscalade.ESCALADE);

        Notification n = service.notifierEscalade(d, h, r);

        assertNotNull(n);
        assertEquals("agent-1", n.getDestinataireId());
        assertEquals(2, n.getPriorite().intValue());
    }

    @Test
    void regleSuperAdminFallbackAgentEnCharge() {
        Dossier d = dossierWithResponsable(null);
        HistoriqueOperation h = ligne(d, "agent-1");
        RegleEscalade r = regle(RegleEscalade.DestinataireEscalade.SUPER_ADMIN,
                RegleEscalade.ActionEscalade.NOTIFICATION);

        Notification n = service.notifierEscalade(d, h, r);

        assertNotNull(n);
        assertEquals("agent-1", n.getDestinataireId());
        assertEquals(0, n.getPriorite().intValue());
    }

    @Test
    void aucunDestinataireRetourneNull() {
        Dossier d = dossierWithResponsable(null);
        HistoriqueOperation h = ligne(d, null);

        Notification n = service.notifierEscalade(d, h, null);

        assertNull(n);
        verify(repository, never()).save(any());
    }

    @Test
    void metadonneesContiennentLeTypeDeDestinataire() {
        Utilisateur resp = utilisateur("Awa Traoré", "awa@dgsi.bf");
        Dossier d = dossierWithResponsable(resp);
        HistoriqueOperation h = ligne(d, null);
        RegleEscalade r = regle(RegleEscalade.DestinataireEscalade.RESPONSABLE_PROCEDURE,
                RegleEscalade.ActionEscalade.ALERTE);

        Notification n = service.notifierEscalade(d, h, r);

        assertNotNull(n.getMetadonneesJson());
        assertTrue(n.getMetadonneesJson().contains("RESPONSABLE_PROCEDURE"));
        assertTrue(n.getMetadonneesJson().contains("Awa Traoré"));
    }
}
