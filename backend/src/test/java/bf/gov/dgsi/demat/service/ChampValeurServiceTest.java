package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.ChampValeur;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.repo.ChampValeurRepository;
import bf.gov.dgsi.demat.procedure.Champ;
import bf.gov.dgsi.demat.procedure.Champ.TypeChamp;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Validation;
import bf.gov.dgsi.demat.procedure.repo.ChampRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChampValeurServiceTest {

    @Mock
    private ChampValeurRepository champValeurRepository;
    @Mock
    private ChampRepository champRepository;
    @Mock
    private Dossier dossier;
    @Mock
    private Operation operation;

    private ChampValeurService service;

    @BeforeEach
    void setUp() {
        service = new ChampValeurService(champValeurRepository, champRepository);
        lenient().when(dossier.getId()).thenReturn(UUID.randomUUID());
        lenient().when(champValeurRepository.save(any(ChampValeur.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        lenient().when(champValeurRepository.findByDossierIdAndChampIdAndCouranteTrue(any(), any()))
                .thenReturn(List.of());
    }

    private Champ champ(String code, TypeChamp type, boolean obligatoire) {
        Champ c = new Champ();
        c.setId(UUID.randomUUID());
        c.setCode(code);
        c.setLibelle("Libellé " + code);
        c.setTypeChamp(type);
        c.setEstObligatoire(obligatoire);
        c.setActive(true);
        c.setOperation(operation);
        return c;
    }

    @Test
    void nombreInvalideEstRefuse() {
        Champ champ = champ("AGE", TypeChamp.NOMBRE, false);

        ChampValidationException e = assertThrows(ChampValidationException.class,
                () -> service.sauvegarderValeur(dossier, champ, "abc", "agent1"));

        assertTrue(e.getErreurs().get(0).contains("nombre"));
        verify(champValeurRepository, never()).save(any());
    }

    @Test
    void champObligatoireVideEstRefuse() {
        Champ champ = champ("NOM", TypeChamp.TEXTE, true);

        ChampValidationException e = assertThrows(ChampValidationException.class,
                () -> service.sauvegarderValeur(dossier, champ, "   ", "agent1"));

        assertTrue(e.getErreurs().get(0).contains("obligatoire"));
    }

    @Test
    void regexNonRespecteeUtiliseLeMessagePersonnalise() {
        Champ champ = champ("CNIB", TypeChamp.TEXTE, true);
        Validation regle = new Validation();
        regle.setType(Validation.TypeValidation.REGEX);
        regle.setParametre("^B[0-9]{8}$");
        regle.setMessage("Numéro CNIB invalide");
        champ.setValidations(List.of(regle));

        ChampValidationException e = assertThrows(ChampValidationException.class,
                () -> service.sauvegarderValeur(dossier, champ, "XYZ", "agent1"));

        assertEquals("Numéro CNIB invalide", e.getErreurs().get(0));
    }

    @Test
    void listeRefuseUneValeurHorsOptions() {
        Champ champ = champ("TYPE_DEMANDEUR", TypeChamp.LISTE, true);
        champ.setOptionsJson("[\"PHYSIQUE\",\"MORALE\"]");

        assertThrows(ChampValidationException.class,
                () -> service.sauvegarderValeur(dossier, champ, "AUTRE", "agent1"));
    }

    private Champ cases(boolean obligatoire) {
        Champ champ = champ("LANGUES", TypeChamp.CASES, obligatoire);
        champ.setOptionsJson("[\"Mooré\", \"Dioula\", \"Dit \\\"autre\\\"\"]");
        return champ;
    }

    @Test
    void casesEnregistreLesValeursCocheesDansLOrdreDuCatalogue() {
        ChampValeur cv = service.sauvegarderValeur(dossier, cases(true),
                "[\"Dit \\\"autre\\\"\",\"Mooré\",\"Mooré\"]", "agent1");

        assertEquals("Mooré, Dit \"autre\"", cv.getValeurText());
        assertEquals("[\"Mooré\",\"Dit \\\"autre\\\"\"]", cv.getValeurJson());
    }

    @Test
    void casesRefuseUneValeurNonProposeeOuUnFormatInvalide() {
        for (String v : List.of("[\"Mooré\",\"Anglais\"]", "Mooré", "[null]")) {
            assertThrows(ChampValidationException.class,
                    () -> service.sauvegarderValeur(dossier, cases(false), v, "agent1"));
        }
    }

    @Test
    void casesToutDecocherEffaceSiFacultatifEtEstRefuseSiObligatoire() {
        assertNull(service.sauvegarderValeur(dossier, cases(false), "[]", "agent1"));
        assertThrows(ChampValidationException.class,
                () -> service.sauvegarderValeur(dossier, cases(true), "[]", "agent1"));
    }

    @Test
    void listeAccepteUneOptionAvecGuillemets() {
        Champ champ = champ("SITUATION", TypeChamp.LISTE, true);
        champ.setOptionsJson("[\"Dit \\\"oui\\\"\"]");
        assertEquals("Dit \"oui\"", service.sauvegarderValeur(dossier, champ, "Dit \"oui\"", "a").getValeurText());
    }

    @Test
    void listeAccepteUneValeurAutoriseeEtLaStockeEnTexte() {
        Champ champ = champ("TYPE_DEMANDEUR", TypeChamp.LISTE, true);
        champ.setOptionsJson("[\"PHYSIQUE\",\"MORALE\"]");

        ChampValeur cv = service.sauvegarderValeur(dossier, champ, "MORALE", "agent1");

        assertEquals("MORALE", cv.getValeurText());
        assertEquals("agent1", cv.getModifiePar());
        assertSame(champ, cv.getChamp());
    }

    @Test
    void modifierHistoriseLAncienneCourantePuisCreeUneNouvelleLigne() {
        Champ champ = champ("AGE", TypeChamp.NOMBRE, false);

        ChampValeur cv = service.sauvegarderValeur(dossier, champ, "42,5", "agent1");

        // Bulk UPDATE (historise l'ancienne courante en DB)
        verify(champValeurRepository).historiser(dossier.getId(), champ.getId());
        // Nouvelle ligne courante=true
        assertTrue(cv.getCourante());
        assertEquals(0, new BigDecimal("42.5").compareTo(cv.getValeurNombre()));
        assertNull(cv.getValeurText());
    }

    @Test
    void dateValideEstStockeeEnLocalDate() {
        Champ champ = champ("DATE_NAISSANCE", TypeChamp.DATE, true);

        ChampValeur cv = service.sauvegarderValeur(dossier, champ, "1990-05-17", "usager1");

        assertEquals(LocalDate.of(1990, 5, 17), cv.getValeurDate());
    }

    @Test
    void valeurVideSurChampFacultatifHistoriseLAncienneCourante() {
        Champ champ = champ("COMMENTAIRE", TypeChamp.TEXTE, false);

        ChampValeur cv = service.sauvegarderValeur(dossier, champ, "", "agent1");

        assertNull(cv);
        verify(champValeurRepository).historiser(dossier.getId(), champ.getId());
        verify(champValeurRepository, never()).deleteAll(any());
    }

    @Test
    void sauvegarderValeursRefuseUnCodeInconnuSansRienEnregistrer() {
        Champ nom = champ("NOM", TypeChamp.TEXTE, false);
        when(champRepository.findByOperationOrderByOrdre(operation)).thenReturn(List.of(nom));

        ChampValidationException e = assertThrows(ChampValidationException.class,
                () -> service.sauvegarderValeurs(dossier, operation,
                        Map.of("NOM", "Ouedraogo", "INCONNU", "x"), "agent1", false));

        assertTrue(e.getErreurs().stream().anyMatch(m -> m.contains("INCONNU")));
        verify(champValeurRepository, never()).save(any());
    }

    @Test
    void brouillonAutoriseLesObligatoiresManquantsMaisPasLaValidationFinale() {
        Champ nom = champ("NOM", TypeChamp.TEXTE, true);
        Champ prenom = champ("PRENOM", TypeChamp.TEXTE, true);
        when(champRepository.findByOperationOrderByOrdre(operation)).thenReturn(List.of(nom, prenom));

        // Brouillon : saisie partielle acceptée
        List<ChampValeur> enregistrees = service.sauvegarderValeurs(
                dossier, operation, Map.of("NOM", "Ouedraogo"), "usager1", false);
        assertEquals(1, enregistrees.size());

        // Validation finale : PRENOM manque
        ChampValidationException e = assertThrows(ChampValidationException.class,
                () -> service.sauvegarderValeurs(
                        dossier, operation, Map.of("NOM", "Ouedraogo"), "usager1", true));
        assertTrue(e.getErreurs().get(0).contains("PRENOM"));
    }

    @Test
    void validerCompletiteDetecteLesChampsObligatoiresSansValeur() {
        Champ nom = champ("NOM", TypeChamp.TEXTE, true);
        when(champRepository.findByOperationOrderByOrdre(operation)).thenReturn(List.of(nom));
        when(champValeurRepository.findByDossierIdAndCouranteTrue(any())).thenReturn(List.of());

        ChampValidationException e = assertThrows(ChampValidationException.class,
                () -> service.validerCompletude(dossier, operation));

        assertEquals(1, e.getErreurs().size());
    }

    @Test
    void fichierVideOuTropGrosEstRefuse() {
        Champ champ = champ("PIECE", TypeChamp.FICHIER, true);

        assertThrows(ChampValidationException.class,
                () -> service.sauvegarderFichier(dossier, champ, "cnib.pdf", "application/pdf", new byte[0], "u"));
        assertThrows(ChampValidationException.class,
                () -> service.sauvegarderFichier(dossier, champ, "cnib.pdf", "application/pdf",
                        new byte[10 * 1024 * 1024 + 1], "u"));
    }
}
