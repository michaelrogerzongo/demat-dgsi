package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.Dossier;
import jakarta.persistence.EntityManager;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DossierServiceTest {

    @Mock private DossierRepository dossierRepository;
    @Mock private EntityManager entityManager;
    @Mock private AuditService auditService;
    @Mock private HistoriqueService historiqueService;
    @Mock private NotificationEmissionService notificationService;

    private DossierService service;

    @BeforeEach
    void setUp() {
        service = new DossierService(dossierRepository, auditService, historiqueService, entityManager, notificationService);
        lenient().when(dossierRepository.save(any(Dossier.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Dossier dossierEn(StatutDossier statut) {
        Dossier d = new Dossier();
        d.setStatut(statut);
        return d;
    }

    private void verifierHistorique(String ancien, String nouveau) {
        verify(historiqueService).enregistrerTransition(
                any(Dossier.class), isNull(), eq(ancien), eq(nouveau), any(), any(AuteurInfo.class), isNull());
    }

    private void verifierAucuneEcriture() {
        verify(historiqueService, never()).enregistrerTransition(any(), any(), any(), any(), any(), any(), any());
        verify(auditService, never()).enregistrerSucces(any(), any(), any(), any(), any(), any());
    }

    @Test
    void createDossierCreeUnBrouillonSansDateDepotEtTraceLaCreation() {
        Dossier d = service.createDossier("REF-001", null, "usager1");
        assertEquals(StatutDossier.BROUILLON, d.getStatut());
        assertNull(d.getDateDepot());
        verify(historiqueService).enregistrerTransition(
                any(Dossier.class), isNull(), isNull(), eq("BROUILLON"), any(), any(AuteurInfo.class), isNull());
        verify(auditService).enregistrerSucces(
                eq("DOSSIER"), any(), eq("CREATION"), isNull(), contains("REF-001"), any(AuteurInfo.class));
    }

    @Test
    void transitionBrouillonVersSoumisFixeDateDepot() {
        Dossier d = dossierEn(StatutDossier.BROUILLON);
        service.transitionnerEtat(d, "SOUMIS", "usager1", "USAGER", null);
        verifierHistorique("BROUILLON", "SOUMIS");
        assertEquals(StatutDossier.SOUMIS, d.getStatut());
        assertNotNull(d.getDateDepot());
        assertNotNull(d.getDateDerniereModification());
    }

    @Test
    void dateDepotNEstPasModifieeAuxTransitionsSuivantes() {
        Dossier d = dossierEn(StatutDossier.SOUMIS);
        Instant depot = Instant.parse("2026-01-15T10:00:00Z");
        d.setDateDepot(depot);
        service.transitionnerEtat(d, "EN_COURS", "agent1", "AGENT", null);
        assertEquals(depot, d.getDateDepot());
        verifierHistorique("SOUMIS", "EN_COURS");
    }

    @Test
    void etatInconnuEstRefuseSansRienEcrire() {
        Dossier d = dossierEn(StatutDossier.BROUILLON);
        assertThrows(IllegalArgumentException.class,
                () -> service.transitionnerEtat(d, "N_IMPORTE_QUOI", "agent1", "AGENT", null));
        assertThrows(IllegalArgumentException.class,
                () -> service.transitionnerEtat(d, null, "agent1", "AGENT", null));
        assertEquals(StatutDossier.BROUILLON, d.getStatut());
        verifierAucuneEcriture();
    }

    @Test
    void transitionInterditeEstRefuseeEtLeStatutResteInchange() {
        Dossier brouillon = dossierEn(StatutDossier.BROUILLON);
        Dossier accepte = dossierEn(StatutDossier.ACCEPTE);
        assertThrows(IllegalStateException.class,
                () -> service.transitionnerEtat(brouillon, "ACCEPTE", "agent1", "AGENT", null));
        assertThrows(IllegalStateException.class,
                () -> service.transitionnerEtat(accepte, "BROUILLON", "agent1", "AGENT", null));
        assertEquals(StatutDossier.BROUILLON, brouillon.getStatut());
        assertEquals(StatutDossier.ACCEPTE, accepte.getStatut());
        verifierAucuneEcriture();
    }

    @Test
    void parcoursNominalJusquALaCloture() {
        Dossier d = dossierEn(StatutDossier.BROUILLON);
        service.transitionnerEtat(d, "SOUMIS", "usager1", "USAGER", null);
        service.transitionnerEtat(d, "EN_COURS", "agent1", "AGENT", null);
        service.transitionnerEtat(d, "ACCEPTE", "agent1", "AGENT", null);
        assertEquals(StatutDossier.ACCEPTE, d.getStatut());
        assertNotNull(d.getDateCloture());
    }

    @Test
    void auditProduitUnJsonEchappePourLeCommentaire() {
        Dossier d = dossierEn(StatutDossier.EN_COURS);
        service.transitionnerEtat(d, "REFUSE", "agent1", "AGENT", "Pièce \"CNIB\" illisible\nà revoir");
        ArgumentCaptor<String> ancienne = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> nouvelle = ArgumentCaptor.forClass(String.class);
        verify(auditService).enregistrerSucces(
                eq("DOSSIER"), any(), eq("TRANSITION_ETAT"), ancienne.capture(), nouvelle.capture(),
                any(AuteurInfo.class));
        assertEquals("{\"statut\":\"EN_COURS\"}", ancienne.getValue());
        assertTrue(nouvelle.getValue().startsWith("{\"statut\":\"REFUSE\""));
        assertTrue(nouvelle.getValue().contains("Pièce \\\"CNIB\\\" illisible\\nà revoir"));
    }

    @Test
    void laSignatureHistoriqueTransmetLAuteurALHistorique() {
        Dossier d = dossierEn(StatutDossier.BROUILLON);
        service.transitionnerEtat(d, "SOUMIS", "usager42", "USAGER", null);
        ArgumentCaptor<AuteurInfo> captor = ArgumentCaptor.forClass(AuteurInfo.class);
        verify(historiqueService).enregistrerTransition(
                any(Dossier.class), isNull(), eq("BROUILLON"), eq("SOUMIS"), any(), captor.capture(), isNull());
        assertEquals("usager42", captor.getValue().id());
        assertEquals("USAGER", captor.getValue().type());
    }

    @Test
    void commentaireObligatoirePourRefuse() {
        Dossier d = dossierEn(StatutDossier.EN_COURS);
        assertThrows(IllegalArgumentException.class,
                () -> service.transitionnerEtat(d, "REFUSE", "agent1", "AGENT", null));
        assertThrows(IllegalArgumentException.class,
                () -> service.transitionnerEtat(d, "REFUSE", "agent1", "AGENT", "  "));
        verifierAucuneEcriture();
    }

    @Test
    void commentaireObligatoirePourEnAttenteComplement() {
        Dossier d = dossierEn(StatutDossier.EN_COURS);
        assertThrows(IllegalArgumentException.class,
                () -> service.transitionnerEtat(d, "EN_ATTENTE_COMPLEMENT", "agent1", "AGENT", null));
        verifierAucuneEcriture();
    }

    @Test
    void roleUsagerObligatoirePourSoumettre() {
        Dossier d = dossierEn(StatutDossier.BROUILLON);
        assertThrows(IllegalStateException.class,
                () -> service.transitionnerEtat(d, "SOUMIS", "agent1", "AGENT", null));
        verifierAucuneEcriture();
    }

    @Test
    void roleAgentObligatoirePourAccepter() {
        Dossier d = dossierEn(StatutDossier.EN_COURS);
        assertThrows(IllegalStateException.class,
                () -> service.transitionnerEtat(d, "ACCEPTE", "usager1", "USAGER", null));
        verifierAucuneEcriture();
    }

    @Test
    void roleAgentObligatoirePourPrendreEnCharge() {
        Dossier d = dossierEn(StatutDossier.SOUMIS);
        assertThrows(IllegalStateException.class,
                () -> service.transitionnerEtat(d, "EN_COURS", "usager1", "USAGER", null));
        verifierAucuneEcriture();
    }

    @Test
    void enAttenteComplementPeutRevenirEnCours() {
        Dossier d = dossierEn(StatutDossier.EN_ATTENTE_COMPLEMENT);
        service.transitionnerEtat(d, "EN_COURS", "agent1", "AGENT", null);
        assertEquals(StatutDossier.EN_COURS, d.getStatut());
    }

    @Test
    void dossierNulEstRefuse() {
        assertThrows(IllegalArgumentException.class,
                () -> service.transitionnerEtat(null, "EN_COURS", "agent1", "AGENT", null));
    }

    @Test
    void usagerPeutRepondreComplement() {
        Dossier d = dossierEn(StatutDossier.EN_ATTENTE_COMPLEMENT);
        service.transitionnerEtat(d, "EN_COURS", "usager1", "USAGER", "Scan fourni");
        assertEquals(StatutDossier.EN_COURS, d.getStatut());
        verifierHistorique("EN_ATTENTE_COMPLEMENT", "EN_COURS");
    }

    @Test
    void usagerNePeutToujoursPasPrendreEnChargeDepuisSoumis() {
        Dossier d = dossierEn(StatutDossier.SOUMIS);
        assertThrows(IllegalStateException.class,
                () -> service.transitionnerEtat(d, "EN_COURS", "usager1", "USAGER", null));
        verifierAucuneEcriture();
    }

    @Test
    void notifieLeCitoyenALaTransition() {
        Dossier d = dossierEn(StatutDossier.BROUILLON);
        service.transitionnerEtat(d, "SOUMIS", "usager1", "USAGER", null);
        verify(notificationService).notifierTransition(
                eq(d), eq(StatutDossier.BROUILLON), eq(StatutDossier.SOUMIS), isNull());
    }
}
