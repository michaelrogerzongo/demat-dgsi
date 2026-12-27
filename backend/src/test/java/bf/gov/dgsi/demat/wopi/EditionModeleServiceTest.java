package bf.gov.dgsi.demat.wopi;

import bf.gov.dgsi.demat.acte.ModeleDocument;
import bf.gov.dgsi.demat.acte.repo.ModeleDocumentRepository;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.service.AuditService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EditionModeleServiceTest {

    @Mock private ModeleDocumentRepository modeles;
    @Mock private ProcedureRepository procedures;
    @Mock private UtilisateurRepository utilisateurs;
    @Mock private CollaboraService collabora;
    @Mock private AuditService audit;

    private final UUID id = UUID.randomUUID();
    private final ModeleDocument modele = new ModeleDocument();
    private final JetonWopiService jetons = new JetonWopiService("une-cle-de-test-suffisamment-longue-pour-hmac", Duration.ofHours(4));
    private EditionModeleService service;

    @BeforeEach
    void setUp() {
        service = new EditionModeleService(modeles, procedures, utilisateurs, jetons, collabora, audit);
        modele.setId(id);
        lenient().when(modeles.findById(id)).thenReturn(Optional.of(modele));
        lenient().when(procedures.findByModeleDocumentId(id)).thenReturn(List.of());
        lenient().when(collabora.urlEditeur(eq(id), any())).thenAnswer(i ->
                "http://localhost:9980/cool.html?WOPISrc=x" + (i.getArgument(1) == ModeAcces.LECTURE ? "&permission=readonly" : ""));
    }

    private JetonWopiService.Jeton jetonDe(EditionModeleService.Session s) {
        return jetons.verifier(s.jeton(), id).orElseThrow();
    }

    @Test
    void unGestionnaireOuvreEnEditionAvecUnJetonEnEdition() {
        EditionModeleService.Session s = service.ouvrir(id, "edition", true, "u-1");

        assertEquals("edition", s.mode());
        assertNull(s.raison());
        assertEquals("http://localhost:9980", s.origineEditeur());
        assertEquals(ModeAcces.EDITION, jetonDe(s).mode());
        assertEquals("u-1", jetonDe(s).utilisateurId());
        assertTrue(s.expireA() > System.currentTimeMillis());
    }

    @Test
    void laLectureSeuleDemandeeNAPasBesoinDeRaison() {
        EditionModeleService.Session s = service.ouvrir(id, "lecture", true, "u-1");

        assertEquals("lecture", s.mode());
        assertNull(s.raison());
        assertEquals(ModeAcces.LECTURE, jetonDe(s).mode());
        assertTrue(s.urlEditeur().endsWith("&permission=readonly"));
    }

    @Test
    void sansDroitDeModifierLeModeleSOuvreEnLectureSeuleAvecLaRaison() {
        EditionModeleService.Session s = service.ouvrir(id, null, false, "u-1");

        assertEquals("lecture", s.mode());
        assertTrue(s.raison().contains("consulter"));
        assertEquals(ModeAcces.LECTURE, jetonDe(s).mode());
    }

    @Test
    void unModeleVerrouilleSOuvreEnLectureSeule() {
        modele.setEditionVerrouillee(true);

        EditionModeleService.Session s = service.ouvrir(id, "edition", true, "u-1");

        assertEquals("lecture", s.mode());
        assertTrue(s.raison().contains("verrouillée"));
    }

    @Test
    void unModelePartageParPlusieursProceduresSOuvreEnLectureSeule() {
        Procedure p = new Procedure();
        p.setLibelle("Certificat de résidence");
        Procedure autre = new Procedure();
        autre.setLibelle("Attestation");
        when(procedures.findByModeleDocumentId(id)).thenReturn(List.of(p, autre));

        EditionModeleService.Session s = service.ouvrir(id, "edition", true, "u-1");

        assertEquals("lecture", s.mode());
        assertTrue(s.raison().contains("Certificat de résidence") && s.raison().contains("Attestation"));
    }

    @Test
    void leModeleDeSaSeuleProcedureSeModifie() {
        when(procedures.findByModeleDocumentId(id)).thenReturn(List.of(new Procedure()));

        EditionModeleService.Session s = service.ouvrir(id, "edition", true, "u-1");

        assertEquals("edition", s.mode());
        assertNull(s.raison());
    }

    @Test
    void unModeInconnuOuUnModeleInconnuSontRefuses() {
        assertThrows(IllegalArgumentException.class, () -> service.ouvrir(id, "ecriture", true, "u-1"));
        assertThrows(RessourceIntrouvableException.class, () -> service.ouvrir(UUID.randomUUID(), "edition", true, "u-1"));
    }

    @Test
    void verrouillerPuisDeverrouillerEstJournaliseAvecLeNomComplet() {
        Utilisateur awa = new Utilisateur();
        awa.setNom("Awa Ouédraogo");
        UUID awaId = UUID.randomUUID();
        when(utilisateurs.findById(awaId)).thenReturn(Optional.of(awa));
        AuteurInfo auteur = new AuteurInfo(awaId.toString(), "awa", "AGENT", null, null);

        service.verrouiller(id, true, auteur);
        assertTrue(modele.isEditionVerrouillee());
        assertEquals("Awa Ouédraogo", modele.getVerrouillePar());
        assertNotNull(modele.getVerrouilleLe());

        service.verrouiller(id, false, auteur);
        assertFalse(modele.isEditionVerrouillee());
        assertNull(modele.getVerrouillePar());
        assertNull(modele.getVerrouilleLe());

        verify(audit).enregistrerSucces(eq("MODELE_DOCUMENT"), eq(id), eq("VERROUILLAGE_EDITION"), anyString(), anyString(), eq(auteur));
        verify(audit).enregistrerSucces(eq("MODELE_DOCUMENT"), eq(id), eq("DEVERROUILLAGE_EDITION"), anyString(), anyString(), eq(auteur));
    }

    @Test
    void verrouillerUnModeleDejaVerrouilleNeChangeRien() {
        modele.setEditionVerrouillee(true);

        service.verrouiller(id, true, new AuteurInfo("x", "x", "AGENT", null, null));

        verify(modeles, never()).save(any());
        verifyNoInteractions(audit);
    }
}
