package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.security.HabilitationService;
import bf.gov.dgsi.demat.acte.ActeDelivre;
import bf.gov.dgsi.demat.acte.repo.ActeDelivreRepository;
import bf.gov.dgsi.demat.acte.StatutActe;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActeDelivreServiceTest {

    @Mock
    private ActeDelivreRepository acteRepository;
    @Mock
    private DossierRepository dossierRepository;
    @Mock
    private AuditService auditService;

    private ActeDelivreService service;

    private final UUID dossierId = UUID.randomUUID();
    private final UUID acteId = UUID.randomUUID();
    private final AuteurInfo agent = new AuteurInfo("agent1", "Awa Traoré", "AGENT", null, null);

    @Mock private HabilitationService habilitation;
    @Mock private ModeleActeService modeles;
    @Mock private NotificationEmissionService notifications;

    @BeforeEach
    void setUp() {
        service = new ActeDelivreService(acteRepository, dossierRepository, auditService, habilitation, modeles, notifications);
        lenient().when(modeles.composer(any(), any(), any())).thenReturn(
                new ModeleActeService.Contenu("Certificat de résidence", "Texte de l'acte", "DGSI", "Awa Traoré", null));
        lenient().when(acteRepository.save(any(ActeDelivre.class))).thenAnswer(inv -> {
            ActeDelivre a = inv.getArgument(0);
            if (a.getId() == null) {
                a.setId(acteId);
            }
            return a;
        });
    }

    private void dossierEn(StatutDossier statut) {
        Dossier d = new Dossier();
        d.setStatut(statut);
        bf.gov.dgsi.demat.procedure.Procedure p = new bf.gov.dgsi.demat.procedure.Procedure();
        p.setCode("CERTIFICAT_RES");
        d.setProcedureVersion(new bf.gov.dgsi.demat.procedure.ProcedureVersion());
        d.getProcedureVersion().setProcedure(p);
        when(dossierRepository.findById(dossierId)).thenReturn(Optional.of(d));
    }

    private ActeDelivre acteEn(StatutActe statut) {
        ActeDelivre a = new ActeDelivre();
        a.setId(acteId);
        a.setTypeActe("CASIER_B3");
        a.setStatut(statut);
        return a;
    }

    private ActeDelivre delivrer() {
        return service.delivrer(dossierId, null, agent);
    }

    @Test
    void delivreUnActeSurUnDossierValideEtTraceLAudit() {
        dossierEn(StatutDossier.ACCEPTE);

        ActeDelivre acte = delivrer();

        assertEquals(StatutActe.VALIDE, acte.getStatut());
        assertEquals("CERTIFICAT_RES", acte.getTypeActe());
        assertEquals("Certificat de résidence", acte.getLibelle());
        assertTrue(acte.getContenuJson().contains("Texte de l'acte"));
        verify(notifications).notifierActe(any(), eq(acte));
        assertEquals("agent1", acte.getAgentDelivreurId());
        assertEquals("Awa Traoré", acte.getAgentDelivreurNom());
        assertTrue(acte.getReference().matches("ACT-\\d{4}-[0-9A-F]{12}"));
        verify(auditService).enregistrerSucces(
                eq("ACTE"), eq(acteId), eq("DELIVRANCE"), isNull(), contains(acte.getReference()), eq(agent));
    }

    @Test
    void refuseUnDossierNonValide() {
        dossierEn(StatutDossier.EN_COURS);

        assertThrows(IllegalStateException.class, this::delivrer);

        verify(acteRepository, never()).save(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void refuseUnSecondActeValideSurLeMemeDossier() {
        dossierEn(StatutDossier.ACCEPTE);
        when(acteRepository.countByDossierIdAndStatut(dossierId, StatutActe.VALIDE)).thenReturn(1L);

        assertThrows(IllegalStateException.class, this::delivrer);

        verify(acteRepository, never()).save(any());
    }

    @Test
    void autoriseUneNouvelleDelivranceApresAnnulation() {
        dossierEn(StatutDossier.ACCEPTE);
        // countByDossierIdAndStatut(dossierId, VALIDE) retourne 0 par défaut (Mockito)
        // → aucun acte VALIDE actif, délivrance autorisée

        assertEquals(StatutActe.VALIDE, delivrer().getStatut());
    }

    @Test
    void uneDelivranceParOperationNeCreePasDeSecondActe() {
        Dossier d = new Dossier();
        d.setId(dossierId);
        d.setProcedureVersion(new bf.gov.dgsi.demat.procedure.ProcedureVersion());
        d.getProcedureVersion().setProcedure(new bf.gov.dgsi.demat.procedure.Procedure());
        when(acteRepository.countByDossierIdAndStatut(dossierId, StatutActe.VALIDE)).thenReturn(1L);

        assertNull(service.delivrerALaFin(d, true, agent));

        verify(acteRepository, never()).save(any());
        verifyNoInteractions(notifications);
    }

    @Test
    void aLaFinLActeEstCreeSeulementSiLeModeleEstPret() {
        dossierEn(StatutDossier.ACCEPTE);
        Dossier d = dossierRepository.findById(dossierId).orElseThrow();

        assertNull(service.delivrerALaFin(d, false, agent));
        d.getProcedureVersion().getProcedure().setModeleDocumentId(UUID.randomUUID());
        ActeDelivre acte = service.delivrerALaFin(d, false, agent);

        assertEquals(StatutActe.VALIDE, acte.getStatut());
        verify(notifications).notifierActe(d, acte);
    }

    @Test
    void uneProcedureSansDocumentNeDelivreRien() {
        dossierEn(StatutDossier.ACCEPTE);
        Dossier d = dossierRepository.findById(dossierId).orElseThrow();
        d.getProcedureVersion().getProcedure().setActeDelivre(false);

        assertThrows(IllegalStateException.class, this::delivrer);
        assertNull(service.delivrerALaFin(d, true, agent));
        verify(acteRepository, never()).save(any());
    }

    @Test
    void refuseUnUsager() {
        AuteurInfo usager = AuteurInfo.of("usager1", "USAGER");

        assertThrows(IllegalStateException.class,
                () -> service.delivrer(dossierId, null, usager));
        assertThrows(IllegalStateException.class, () -> service.annuler(acteId, "Erreur", usager));
        assertThrows(IllegalStateException.class, () -> service.revoquer(acteId, "Fraude", usager));

        verifyNoInteractions(acteRepository, dossierRepository, auditService);
    }

    @Test
    void refuseUneDateDExpirationPassee() {
        Instant hier = Instant.now().minus(1, ChronoUnit.DAYS);

        assertThrows(IllegalArgumentException.class,
                () -> service.delivrer(dossierId, hier, agent));

        verifyNoInteractions(acteRepository);
    }

    @Test
    void annuleEtRevoqueAvecMotif() {
        when(acteRepository.findById(acteId))
                .thenReturn(Optional.of(acteEn(StatutActe.VALIDE)), Optional.of(acteEn(StatutActe.VALIDE)));

        ActeDelivre annule = service.annuler(acteId, "  Erreur de saisie ", agent);
        ActeDelivre revoque = service.revoquer(acteId, "Fraude constatée", agent);

        assertEquals(StatutActe.ANNULE, annule.getStatut());
        assertEquals("Erreur de saisie", annule.getMotifRevocation());
        assertEquals(StatutActe.REVOQUE, revoque.getStatut());
        verify(auditService).enregistrerSucces(
                eq("ACTE"), eq(acteId), eq("ANNULATION"), any(), contains("Erreur de saisie"), eq(agent));
        verify(auditService).enregistrerSucces(
                eq("ACTE"), eq(acteId), eq("REVOCATION"), any(), contains("Fraude"), eq(agent));
    }

    @Test
    void lesEtatsAnnuleEtRevoqueSontDefinitifs() {
        when(acteRepository.findById(acteId))
                .thenReturn(Optional.of(acteEn(StatutActe.ANNULE)), Optional.of(acteEn(StatutActe.REVOQUE)));

        assertThrows(IllegalStateException.class, () -> service.revoquer(acteId, "Motif", agent));
        assertThrows(IllegalStateException.class, () -> service.annuler(acteId, "Motif", agent));

        verify(acteRepository, never()).save(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void leMotifEstObligatoire() {
        assertThrows(IllegalArgumentException.class, () -> service.annuler(acteId, "  ", agent));
        assertThrows(IllegalArgumentException.class, () -> service.revoquer(acteId, null, agent));

        verifyNoInteractions(acteRepository, auditService);
    }
}
