package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.repo.DossierVersionUsageRepository;
import bf.gov.dgsi.demat.dto.ContenuVersionAdminDto.*;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Champ;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.StatutVersion;
import bf.gov.dgsi.demat.procedure.repo.ChampRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureVersionRepository;
import bf.gov.dgsi.demat.procedure.repo.TypeOperationReferentielRepository;
import bf.gov.dgsi.demat.procedure.repo.RegleEscaladeRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationIntervenantRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationDocumentExigeRepository;
import bf.gov.dgsi.demat.procedure.TypeOperationReferentiel;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ContenuVersionAdminServiceTest {

    @Mock private ProcedureRepository procedureRepository;
    @Mock private ProcedureVersionRepository versionRepository;
    @Mock private OperationRepository operationRepository;
    @Mock private ChampRepository champRepository;
    @Mock private DossierVersionUsageRepository usageRepository;
    @Mock private AuditService auditService;
    @Mock private TypeOperationReferentielRepository typeOperationReferentielRepository;
    @Mock private RegleEscaladeRepository regleEscaladeRepository;
    @Mock private OperationIntervenantRepository intervenantRepository;
    @Mock private OperationDocumentExigeRepository documentExigeRepository;

    private ContenuVersionAdminService service;

    private final AuteurInfo admin = new AuteurInfo("kc-1", "admin", "ADMIN", null, null);
    private Procedure procedure;
    private ProcedureVersion version;
    private final List<Operation> operations = new ArrayList<>();
    private final List<Champ> champs = new ArrayList<>();

    @BeforeEach
    void setUp() {
        service = new ContenuVersionAdminService(procedureRepository, versionRepository, operationRepository,
                champRepository, usageRepository, auditService, typeOperationReferentielRepository,
                regleEscaladeRepository, intervenantRepository, documentExigeRepository);

        procedure = new Procedure();
        procedure.setId(UUID.randomUUID());
        procedure.setCode("CASIER_JUD");
        version = new ProcedureVersion();
        version.setId(UUID.randomUUID());
        version.setProcedure(procedure);
        version.setVersionNumero(2);
        version.setStatut(StatutVersion.BROUILLON);

        lenient().when(procedureRepository.findByCode("CASIER_JUD")).thenReturn(procedure);
        lenient().when(versionRepository.findByProcedureAndVersionNumero(procedure, 2)).thenReturn(version);
        lenient().when(usageRepository.existsByProcedureVersionId(version.getId())).thenReturn(false);
        lenient().when(operationRepository.findByProcedureVersionOrderByOrdre(version)).thenAnswer(inv ->
                operations.stream().sorted(java.util.Comparator.comparing(Operation::getOrdre)).toList());
        lenient().when(operationRepository.findById(any(UUID.class))).thenAnswer(inv ->
                operations.stream().filter(o -> o.getId().equals(inv.getArgument(0))).findFirst());
        lenient().when(champRepository.findById(any(UUID.class))).thenAnswer(inv ->
                champs.stream().filter(c -> c.getId().equals(inv.getArgument(0))).findFirst());
        lenient().when(champRepository.findByOperationOrderByOrdre(any(Operation.class))).thenAnswer(inv ->
                champs.stream().filter(c -> c.getOperation().getId().equals(((Operation) inv.getArgument(0)).getId()))
                        .sorted(java.util.Comparator.comparing(Champ::getOrdre)).toList());
        lenient().when(operationRepository.save(any(Operation.class))).thenAnswer(inv -> {
            Operation o = inv.getArgument(0);
            if (o.getId() == null) o.setId(UUID.randomUUID());
            if (!operations.contains(o)) operations.add(o);
            return o;
        });
        lenient().when(champRepository.save(any(Champ.class))).thenAnswer(inv -> {
            Champ c = inv.getArgument(0);
            if (c.getId() == null) c.setId(UUID.randomUUID());
            if (!champs.contains(c)) champs.add(c);
            return c;
        });
        lenient().when(typeOperationReferentielRepository.existsById(anyString())).thenReturn(true);
        lenient().when(intervenantRepository.findByOperationIdIn(any())).thenReturn(java.util.List.of());
        lenient().when(documentExigeRepository.findByOperationIdIn(any())).thenReturn(java.util.List.of());
        lenient().when(intervenantRepository.findByOperationId(any())).thenReturn(java.util.List.of());
        lenient().when(documentExigeRepository.findByOperationId(any())).thenReturn(java.util.List.of());
        lenient().when(typeOperationReferentielRepository.findByActifTrueOrderByNomAsc()).thenReturn(
                List.of(
                        new TypeOperationReferentiel("SAISIE", "Saisie"),
                        new TypeOperationReferentiel("VALIDATION", "Validation"),
                        new TypeOperationReferentiel("INSTRUCTION", "Instruction"),
                        new TypeOperationReferentiel("DECISION", "Décision"),
                        new TypeOperationReferentiel("DELIVRANCE", "Délivrance"),
                        new TypeOperationReferentiel("CLOTURE", "Clôture"),
                        new TypeOperationReferentiel("NOTIFICATION", "Notification"),
                        new TypeOperationReferentiel("EXTERNE", "Étape externe")
                ));
    }

    private Operation operation(String code, int ordre) {
        Operation o = new Operation();
        o.setId(UUID.randomUUID());
        o.setProcedureVersion(version);
        o.setCode(code);
        o.setLibelle("Opération " + code);
        o.setOrdre(ordre);
        o.setTypeOperation("SAISIE");
        operations.add(o);
        return o;
    }

    private Champ champ(Operation op, String code, int ordre) {
        Champ c = new Champ();
        c.setId(UUID.randomUUID());
        c.setOperation(op);
        c.setCode(code);
        c.setLibelle("Champ " + code);
        c.setTypeChamp(Champ.TypeChamp.TEXTE);
        c.setOrdre(ordre);
        champs.add(c);
        return c;
    }

    private ChampCreation nouveauChamp(String code, String type, List<String> options, String regex) {
        List<ValidationRule> validations = regex == null
                ? null
                : List.of(new ValidationRule("REGEX", regex, null));
        return new ChampCreation(code, "Libellé " + code, null, type, options, validations,
                true, null, null, null, null);
    }

    // ---------------------------------------------------------------- lecture

    @Test
    void contenuListeOperationsEtChampsEtIndiqueQueLaVersionEstModifiable() {
        Operation o1 = operation("DEPOT", 1);
        champ(o1, "NOM", 1);
        Contenu c = service.contenu("casier_jud", 2);
        assertTrue(c.modifiable());
        assertNull(c.raisonVerrou());
        assertEquals(1, c.operations().size());
        assertEquals("NOM", c.operations().get(0).champs().get(0).code());
    }

    @Test
    void uneVersionEnVigueurEstVerrouillee() {
        version.setStatut(StatutVersion.EN_VIGUEUR);
        Contenu c = service.contenu("CASIER_JUD", 2);
        assertFalse(c.modifiable());
        assertTrue(c.raisonVerrou().contains("figée"));
    }

    @Test
    void uneVersionUtiliseeParUnDossierEstVerrouillee() {
        lenient().when(usageRepository.existsByProcedureVersionId(version.getId())).thenReturn(true);
        assertFalse(service.contenu("CASIER_JUD", 2).modifiable());
    }

    // ---------------------------------------------------------------- opérations

    @Test
    void creerOperationPrendLeRangSuivantEtTraceLAction() {
        operation("DEPOT", 1);
        OperationVue v = service.creerOperation("CASIER_JUD", 2,
                new OperationCreation("verification", "Vérification des pièces", null, "validation", null, 3, null), admin);
        assertEquals("VERIFICATION", v.code());
        assertEquals(2, v.ordre());
        assertEquals("VALIDATION", v.typeOperation());
        assertEquals(3, v.delaiJours());
        assertTrue(v.estObligatoire());
        verify(auditService).enregistrerSucces(eq("OPERATION"), any(UUID.class), eq("CREATION"), isNull(), any(), eq(admin));
    }

    @Test
    void creerOperationSurVersionVerrouilleeEchoue() {
        version.setStatut(StatutVersion.REMPLACEE);
        assertThrows(ConflitException.class, () -> service.creerOperation("CASIER_JUD", 2,
                new OperationCreation("A", "A", null, null, null, null, null), admin));
        verify(operationRepository, never()).save(any());
    }

    @Test
    void creerOperationAvecCodeExistantEchoue() {
        operation("DEPOT", 1);
        assertThrows(ConflitException.class, () -> service.creerOperation("CASIER_JUD", 2,
                new OperationCreation("depot", "Autre", null, null, null, null, null), admin));
    }

    @Test
    void modifierOperationNeChangePasLeCode() {
        Operation o = operation("DEPOT", 1);
        OperationVue v = service.modifierOperation("CASIER_JUD", 2, o.getId(),
                new OperationModification("Dépôt de la demande", "desc", "SAISIE", true, true, 5, null), admin);
        assertEquals("DEPOT", v.code());
        assertEquals("Dépôt de la demande", v.libelle());
        assertEquals(5, v.delaiJours());
    }

    @Test
    void uneOperationHorsDeLaVersionEstIntrouvable() {
        assertThrows(RessourceIntrouvableException.class, () -> service.modifierOperation("CASIER_JUD", 2,
                UUID.randomUUID(), new OperationModification("X", null, null, null, null, null, null), admin));
    }

    @Test
    void reordonnerOperationsRenumeroteDe1AN() {
        Operation a = operation("A", 1);
        Operation b = operation("B", 2);
        Operation c = operation("C", 3);
        List<OperationVue> v = service.reordonnerOperations("CASIER_JUD", 2,
                new NouvelOrdre(List.of(c.getId(), a.getId(), b.getId())), admin);
        assertEquals(List.of("C", "A", "B"), v.stream().map(OperationVue::code).toList());
        assertEquals(1, c.getOrdre());
    }

    @Test
    void reordonnerOperationsAvecListeIncompleteEchoue() {
        Operation a = operation("A", 1);
        operation("B", 2);
        assertThrows(IllegalArgumentException.class, () -> service.reordonnerOperations("CASIER_JUD", 2,
                new NouvelOrdre(List.of(a.getId())), admin));
    }

    @Test
    void supprimerOperationSupprimeSesChampsEtRenumerote() {
        Operation a = operation("A", 1);
        Operation b = operation("B", 2);
        champ(a, "X", 1);
        service.supprimerOperation("CASIER_JUD", 2, a.getId(), admin);
        verify(champRepository).deleteAll(any());
        verify(operationRepository).delete(a);
        assertEquals(1, b.getOrdre());
    }

    // ---------------------------------------------------------------- champs

    @Test
    void creerChampListeConstruitLeJsonDesOptions() {
        Operation o = operation("DEPOT", 1);
        ChampVue v = service.creerChamp("CASIER_JUD", 2, o.getId(),
                nouveauChamp("situation", "liste", List.of("Célibataire", "Marié(e)", "Dit \"oui\""), null), admin);
        assertEquals("SITUATION", v.code());
        assertEquals("LISTE", v.typeChamp());
        assertEquals("[\"Célibataire\",\"Marié(e)\",\"Dit \\\"oui\\\"\"]", v.optionsJson());
        assertEquals(1, v.ordre());
    }

    @Test
    void creerChampCasesDemandeEtGardeSesValeurs() {
        Operation o = operation("DEPOT", 1);
        ChampVue v = service.creerChamp("CASIER_JUD", 2, o.getId(),
                nouveauChamp("langues", "CASES", List.of("Mooré", "Dioula"), null), admin);
        assertEquals("[\"Mooré\",\"Dioula\"]", v.optionsJson());
        assertThrows(IllegalArgumentException.class, () -> service.creerChamp("CASIER_JUD", 2, o.getId(),
                nouveauChamp("vide", "CASES", List.of(), null), admin));
    }

    @Test
    void creerChampListeSansOptionEchoue() {
        Operation o = operation("DEPOT", 1);
        assertThrows(IllegalArgumentException.class, () -> service.creerChamp("CASIER_JUD", 2, o.getId(),
                nouveauChamp("s", "LISTE", List.of(" "), null), admin));
        assertThrows(IllegalArgumentException.class, () -> service.creerChamp("CASIER_JUD", 2, o.getId(),
                nouveauChamp("s", "LISTE", List.of("Oui", "Oui"), null), admin));
    }

    @Test
    void creerChampAvecExpressionInvalideEtTypeInconnuEchoue() {
        Operation o = operation("DEPOT", 1);
        assertThrows(IllegalArgumentException.class, () -> service.creerChamp("CASIER_JUD", 2, o.getId(),
                nouveauChamp("n", "TEXTE", null, "([a-z"), admin));
        assertThrows(IllegalArgumentException.class, () -> service.creerChamp("CASIER_JUD", 2, o.getId(),
                nouveauChamp("n", "HOLOGRAMME", null, null), admin));
    }

    @Test
    void creerChampAvecCodeExistantDansLOperationEchoue() {
        Operation o = operation("DEPOT", 1);
        champ(o, "NOM", 1);
        assertThrows(ConflitException.class, () -> service.creerChamp("CASIER_JUD", 2, o.getId(),
                nouveauChamp("nom", "TEXTE", null, null), admin));
    }

    @Test
    void modifierChampGardeLesOptionsSiLeTypeNeChangePas() {
        Operation o = operation("DEPOT", 1);
        Champ c = champ(o, "MONTANT_FRAIS", 1);
        c.setTypeChamp(Champ.TypeChamp.MONTANT);
        c.setOptionsJson("{\"devise\":\"XOF\"}");
        ChampVue v = service.modifierChamp("CASIER_JUD", 2, c.getId(), new ChampModification("Frais", null,
                "MONTANT", null, null, true, null, null, null, null, null), admin);
        assertEquals("{\"devise\":\"XOF\"}", v.optionsJson());
        assertEquals("MONTANT_FRAIS", v.code());
    }

    @Test
    void deplacerUnChampVersUneAutreOperationRenumeroteLesDeuxOperations() {
        Operation o1 = operation("DEPOT", 1);
        Operation o2 = operation("VERIF", 2);
        Champ a = champ(o1, "A", 1);
        Champ b = champ(o1, "B", 2);
        Champ x = champ(o2, "X", 1);

        service.deplacerChamp("CASIER_JUD", 2, a.getId(), new Deplacement(o2.getId(), 0), admin);

        assertEquals(o2.getId(), a.getOperation().getId());
        assertEquals(1, a.getOrdre());
        assertEquals(2, x.getOrdre());
        assertEquals(1, b.getOrdre());
        verify(auditService).enregistrerSucces(eq("CHAMP"), eq(a.getId()), eq("DEPLACEMENT"), any(), any(), eq(admin));
    }

    @Test
    void deplacerUnChampVersUneOperationOuLeCodeExisteDejaEchoue() {
        Operation o1 = operation("DEPOT", 1);
        Operation o2 = operation("VERIF", 2);
        Champ a = champ(o1, "NOM", 1);
        champ(o2, "NOM", 1);
        assertThrows(ConflitException.class, () -> service.deplacerChamp("CASIER_JUD", 2, a.getId(),
                new Deplacement(o2.getId(), 0), admin));
        assertEquals(o1.getId(), a.getOperation().getId());
    }

    @Test
    void reordonnerChampsDansUneOperation() {
        Operation o = operation("DEPOT", 1);
        Champ a = champ(o, "A", 1);
        Champ b = champ(o, "B", 2);
        List<ChampVue> v = service.reordonnerChamps("CASIER_JUD", 2, o.getId(),
                new NouvelOrdre(List.of(b.getId(), a.getId())), admin);
        assertEquals(List.of("B", "A"), v.stream().map(ChampVue::code).toList());
    }

    @Test
    void supprimerUnChampDUneVersionVerrouilleeEchoue() {
        Operation o = operation("DEPOT", 1);
        Champ c = champ(o, "NOM", 1);
        version.setStatut(StatutVersion.EN_VIGUEUR);
        assertThrows(ConflitException.class, () -> service.supprimerChamp("CASIER_JUD", 2, c.getId(), admin));
        verify(champRepository, never()).delete(any());
    }

    @Test
    void supprimerUnChampDansUneVersionEnBrouillon() {
        Operation o = operation("DEPOT", 1);
        Champ c = champ(o, "NOM", 1);
        service.supprimerChamp("CASIER_JUD", 2, c.getId(), admin);
        verify(champRepository).delete(c);
    }

    @Test
    void lesTypesProposesCorrespondentAuxEnumerations() {
        Types t = service.types();
        assertEquals(Champ.TypeChamp.values().length, t.typesChamp().size());
        assertEquals(8, t.typesOperation().size());
        assertEquals("Liste déroulante", t.typesChamp().stream()
                .filter(x -> x.code().equals("LISTE")).findFirst().orElseThrow().libelle());
    }
}
