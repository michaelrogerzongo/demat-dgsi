package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.ChampValeur;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.repo.ChampValeurRepository;
import bf.gov.dgsi.demat.dto.ModeleDocumentDto;
import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.procedure.Champ;
import bf.gov.dgsi.demat.procedure.Champ.TypeChamp;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.repo.*;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.ModeleActeService.Modification;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ModeleActeServiceTest {

    @Mock private ProcedureRepository procedures;
    @Mock private ProcedureVersionRepository versions;
    @Mock private OperationRepository operations;
    @Mock private ChampRepository champs;
    @Mock private ChampValeurRepository valeurs;
    @Mock private UtilisateurRepository utilisateurs;
    @Mock private AuditService audit;
    @Mock private ModeleDocumentService documents;

    private final AuteurInfo manager = new AuteurInfo("m", "Salif", "AGENT", null, null);
    private final Procedure procedure = new Procedure();
    private final ProcedureVersion version = new ProcedureVersion();
    private ModeleActeService service;

    @BeforeEach
    void setUp() {
        service = new ModeleActeService(procedures, versions, operations, champs, valeurs, utilisateurs, audit, documents);
        procedure.setCode("CERT");
        procedure.setLibelle("Certificat de résidence");
        Organisation o = new Organisation();
        o.setNom("Mairie");
        procedure.setOrganisation(o);
        version.setProcedure(procedure);
        lenient().when(procedures.findByCode("CERT")).thenReturn(procedure);
        Operation op = new Operation();
        lenient().when(versions.findByProcedureOrderByVersionNumero(procedure)).thenReturn(List.of(version));
        lenient().when(operations.findByProcedureVersionOrderByOrdre(version)).thenReturn(List.of(op));
        lenient().when(champs.findByOperationOrderByOrdre(op))
                .thenReturn(List.of(champ("QUARTIER", TypeChamp.TEXTE), champ("PIECE", TypeChamp.FICHIER)));
    }

    private static Champ champ(String code, TypeChamp type) {
        Champ c = new Champ();
        c.setCode(code);
        c.setLibelle(code);
        c.setTypeChamp(type);
        return c;
    }

    private static ChampValeur valeur(String code, TypeChamp type) {
        ChampValeur v = new ChampValeur();
        v.setChamp(champ(code, type));
        return v;
    }

    private Dossier dossier() {
        Dossier d = new Dossier();
        d.setReference("D-0042");
        d.setUsagerNom("Fatimata Ilboudo");
        d.setProcedureVersion(version);
        return d;
    }

    @Test
    void sansModeleLActePorteLeNomDeLaProcedure() {
        var contenu = service.composer(dossier(), manager, "ACT-1");

        assertEquals("Certificat de résidence", contenu.titre());
        assertEquals("Mairie", contenu.organisation());
        assertTrue(contenu.texte().contains("Fatimata Ilboudo") && contenu.texte().contains("D-0042"));
    }

    @Test
    void lesReponsesRemplissentLeTexteSansEtreInterpretees() {
        procedure.setActeTexte("{demandeur} habite {QUARTIER} depuis le {DEPUIS}. {ABSENT}");
        ChampValeur quartier = valeur("QUARTIER", TypeChamp.TEXTE);
        quartier.setValeurText("Tampouy {dossier} $1");
        ChampValeur depuis = valeur("DEPUIS", TypeChamp.DATE);
        depuis.setValeurDate(LocalDate.of(2020, 5, 1));
        ChampValeur piege = valeur("DEMANDEUR", TypeChamp.TEXTE);
        piege.setValeurText("Quelqu'un d'autre");
        when(valeurs.findByDossierIdAndCouranteTrue(any())).thenReturn(List.of(quartier, depuis, piege));

        assertEquals("Fatimata Ilboudo habite Tampouy {dossier} $1 depuis le 01/05/2020. (non renseigné)",
                service.composer(dossier(), manager, "ACT-1").texte());
    }

    @Test
    void enregistreUnTexteDontLesInformationsExistent() {
        var vue = service.enregistrer("cert", new Modification(" Certificat ", "{demandeur}, {quartier}", false, null), manager);

        assertEquals("Certificat", vue.titre());
        assertEquals("{demandeur}, {quartier}", procedure.getActeTexte());
        assertFalse(vue.delivre());
        verify(procedures).save(procedure);
    }

    @Test
    void refuseUneInformationInconnueOuUnFichier() {
        assertThrows(IllegalArgumentException.class,
                () -> service.enregistrer("CERT", new Modification(null, "{INCONNU}", null, null), manager));
        assertThrows(IllegalArgumentException.class,
                () -> service.enregistrer("CERT", new Modification(null, "{PIECE}", null, null), manager));
        verify(procedures, never()).save(any());
    }

    @Test
    void choisitUnModeleDeLOrganisationDontLesInformationsExistent() {
        UUID bon = modele(), incomplet = modele(), sansCode = modele();
        when(documents.utilisables(procedure.getOrganisation())).thenReturn(List.of(vue(bon), vue(incomplet), vue(sansCode)));
        when(documents.variables(bon)).thenReturn(Set.of("demandeur", "Quartier"));
        when(documents.variables(incomplet)).thenReturn(Set.of("demandeur", "SALAIRE"));

        var e = assertThrows(IllegalArgumentException.class, () -> choisir(incomplet));
        assertTrue(e.getMessage().contains("{SALAIRE}") && !e.getMessage().contains("{demandeur}"));
        when(documents.variables(sansCode)).thenReturn(Set.of());
        assertThrows(IllegalArgumentException.class, () -> choisir(sansCode));
        assertThrows(IllegalArgumentException.class, () -> choisir(modele())); // autre organisation
        assertNull(procedure.getModeleDocumentId());

        choisir(bon);
        assertEquals(bon, procedure.getModeleDocumentId());
        choisir(null);
        assertNull(procedure.getModeleDocumentId());
    }

    @Test
    void lActeUtiliseLeModeleChoisi() {
        UUID id = modele();
        procedure.setModeleDocumentId(id);
        when(documents.produire(eq(id), any(), eq("ACT-1"))).thenAnswer(inv -> {
            java.util.function.UnaryOperator<String> valeurs = inv.getArgument(1);
            return (valeurs.apply("Demandeur") + valeurs.apply("reference") + valeurs.apply("telephone")).getBytes();
        });

        assertEquals("Fatimata IlboudoACT-1(non renseigné)",
                new String(service.composer(dossier(), manager, "ACT-1").pdf()));
    }

    private static UUID modele() {
        return UUID.randomUUID();
    }

    private static ModeleDocumentDto vue(UUID id) {
        return new ModeleDocumentDto(id, "M", "m.docx", null, "Mairie", null, 0);
    }

    private void choisir(UUID id) {
        service.enregistrer("CERT", new Modification(null, null, null, id), manager);
    }
}
