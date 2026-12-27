package bf.gov.dgsi.demat.wopi;

import bf.gov.dgsi.demat.acte.ModeleDocument;
import bf.gov.dgsi.demat.acte.repo.ModeleDocumentRepository;
import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.service.AuditService;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WopiServiceTest {

    @Mock private ModeleDocumentRepository modeles;
    @Mock private ProcedureRepository procedures;
    @Mock private UtilisateurRepository utilisateurs;
    @Mock private AuditService audit;

    private final Instant maintenant = Instant.parse("2026-12-27T10:00:00.123456Z");
    private final Instant ouverture = Instant.parse("2026-12-20T08:30:00.654321Z");
    private final UUID id = UUID.randomUUID();
    private final Utilisateur awa = new Utilisateur();
    private final ModeleDocument modele = new ModeleDocument();
    private JetonWopiService jetons;
    private WopiService service;

    @BeforeEach
    void setUp() {
        Clock horloge = Clock.fixed(maintenant, ZoneOffset.UTC);
        jetons = new JetonWopiService("une-cle-de-test-suffisamment-longue-pour-hmac", Duration.ofHours(4), horloge);
        service = new WopiService(modeles, procedures, utilisateurs, jetons, audit, "http://localhost:4200", horloge);

        awa.setId(UUID.randomUUID());
        awa.setNom("Awa Ouédraogo");
        awa.setActif(true);
        Organisation dgsi = new Organisation();
        dgsi.setId(UUID.randomUUID());
        modele.setId(id);
        modele.setOrganisation(dgsi);
        modele.setNom("Attestation");
        modele.setFichierNom("attestation.docx");
        modele.setFichierDonnees(Docx.valide());
        modele.setDateModification(ouverture);

        lenient().when(utilisateurs.findById(awa.getId())).thenReturn(Optional.of(awa));
        lenient().when(modeles.findById(id)).thenReturn(Optional.of(modele));
        lenient().when(modeles.trouverPourEcriture(id)).thenReturn(Optional.of(modele));
        lenient().when(procedures.findByModeleDocumentId(id)).thenReturn(List.of());
    }

    private String jeton(ModeAcces mode) {
        return jetons.emettre(id, awa.getId().toString(), mode).valeur();
    }

    private int statut(Runnable appel) {
        return assertThrows(WopiException.class, appel::run).statut();
    }

    // ------------------------------------------------------------ CheckFileInfo

    @Test
    void enEditionLeFichierEstModifiable() {
        Map<String, Object> info = service.informations(id, jeton(ModeAcces.EDITION));

        assertEquals("attestation.docx", info.get("BaseFileName"));
        assertEquals("Awa Ouédraogo", info.get("UserFriendlyName"));
        assertEquals(true, info.get("UserCanWrite"));
        assertEquals(false, info.get("ReadOnly"));
        assertEquals("1", info.get("Version"));
        assertEquals(ouverture.toString(), info.get("LastModifiedTime"));
        assertEquals("http://localhost:4200", info.get("PostMessageOrigin"));
        assertEquals(true, info.get("UserCanNotWriteRelative"));
    }

    @Test
    void lectureSeuleSiLeJetonLeDitSiLeModeleEstVerrouilleOuUtilise() {
        assertEquals(false, service.informations(id, jeton(ModeAcces.LECTURE)).get("UserCanWrite"));

        modele.setEditionVerrouillee(true);
        assertEquals(false, service.informations(id, jeton(ModeAcces.EDITION)).get("UserCanWrite"));

        modele.setEditionVerrouillee(false);
        when(procedures.findByModeleDocumentId(id)).thenReturn(List.of(new Procedure()));
        assertEquals(true, service.informations(id, jeton(ModeAcces.EDITION)).get("UserCanWrite")); // sa seule procédure

        when(procedures.findByModeleDocumentId(id)).thenReturn(List.of(new Procedure(), new Procedure()));
        Map<String, Object> info = service.informations(id, jeton(ModeAcces.EDITION));
        assertEquals(false, info.get("UserCanWrite"));
        assertEquals(true, info.get("DisableExport"));
    }

    @Test
    void sansJetonValideOuAvecUnCompteDesactiveLAccesEstRefuse() {
        assertEquals(401, statut(() -> service.informations(id, "faux")));
        assertEquals(401, statut(() -> service.lire(id, null)));
        assertEquals(401, statut(() -> service.informations(UUID.randomUUID(), jeton(ModeAcces.EDITION))));

        awa.setActif(false);
        assertEquals(401, statut(() -> service.lire(id, jeton(ModeAcces.LECTURE))));
    }

    // ------------------------------------------------------------ GetFile

    @Test
    void laLectureRendLeFichierEtSaVersion() {
        WopiService.Contenu c = service.lire(id, jeton(ModeAcces.LECTURE));

        assertArrayEquals(modele.getFichierDonnees(), c.octets());
        assertEquals(1, c.version());
    }

    // ------------------------------------------------------------ PutFile

    @Test
    void lEnregistrementRemplaceLeFichierAugmenteLaVersionEtEstJournalise() {
        byte[] nouveau = Docx.valide();

        Map<String, Object> reponse = service.ecrire(id, jeton(ModeAcces.EDITION), nouveau, ouverture.toString(), "10.0.0.1", "Collabora");

        // On enregistre l'archive reconstruite par le contrôle, pas les octets reçus.
        assertNotSame(nouveau, modele.getFichierDonnees());
        assertEquals(ValidateurDocx.partie(nouveau, "word/document.xml"),
                ValidateurDocx.partie(modele.getFichierDonnees(), "word/document.xml"));
        assertEquals(2, modele.getNumeroVersion());
        assertEquals("Awa Ouédraogo", modele.getModifiePar());
        assertEquals(Instant.parse("2026-12-27T10:00:00.123Z"), modele.getDateModification());
        assertEquals("2026-12-27T10:00:00.123Z", reponse.get("LastModifiedTime"));
        verify(modeles).save(modele);
        verify(audit).enregistrerSucces(eq("MODELE_DOCUMENT"), eq(id), eq("MODIFICATION_EDITEUR"), anyString(), anyString(),
                argThat(a -> a.id().equals(awa.getId().toString()) && "10.0.0.1".equals(a.ipAdresse())));
    }

    @Test
    void sansHorodatageLEnregistrementEstAccepte() {
        service.ecrire(id, jeton(ModeAcces.EDITION), Docx.valide(), null, null, null);

        assertEquals(2, modele.getNumeroVersion());
    }

    @Test
    void laDateAvanceToujoursMemeSiLHorlogeRecule() {
        modele.setDateModification(maintenant.plusSeconds(60));

        service.ecrire(id, jeton(ModeAcces.EDITION), Docx.valide(), null, null, null);

        assertEquals(Instant.parse("2026-12-27T10:01:00.124Z"), modele.getDateModification());
    }

    @Test
    void unModeleChangeDepuisSonOuvertureDonneUnConflit() {
        WopiException e = assertThrows(WopiException.class, () ->
                service.ecrire(id, jeton(ModeAcces.EDITION), Docx.valide(), "2026-12-19T00:00:00Z", null, null));

        assertEquals(409, e.statut());
        assertEquals(WopiService.CONFLIT_COLLABORA, e.corps().get("COOLStatusCode"));
        verify(modeles, never()).save(any());
    }

    @Test
    void lEnregistrementEstRefuseEnLectureSeuleSurUnModeleVerrouilleOuUtilise() {
        assertEquals(403, statut(() -> service.ecrire(id, jeton(ModeAcces.LECTURE), Docx.valide(), null, null, null)));

        // Éditeur ouvert avant le verrouillage : le serveur refuse quand même.
        String ouvertAvant = jeton(ModeAcces.EDITION);
        modele.setEditionVerrouillee(true);
        WopiException verrou = assertThrows(WopiException.class,
                () -> service.ecrire(id, ouvertAvant, Docx.valide(), null, null, null));
        assertEquals(403, verrou.statut());
        assertTrue(verrou.getMessage().contains("verrouillé"));

        modele.setEditionVerrouillee(false);
        when(procedures.findByModeleDocumentId(id)).thenReturn(List.of(new Procedure(), new Procedure()));
        assertEquals(403, statut(() -> service.ecrire(id, jeton(ModeAcces.EDITION), Docx.valide(), null, null, null)));

        assertEquals(1, modele.getNumeroVersion());
        verify(modeles, never()).save(any());
        verifyNoInteractions(audit);
    }

    @Test
    void unFichierPiegeNEstPasEnregistre() {
        Map<String, String> parties = Docx.base();
        parties.put("word/vbaProject.bin", "macro");

        assertThrows(IllegalArgumentException.class,
                () -> service.ecrire(id, jeton(ModeAcces.EDITION), Docx.zip(parties), null, null, null));
        verify(modeles, never()).save(any());
    }
}
