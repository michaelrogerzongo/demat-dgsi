package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.repo.ChampValeurRepository;
import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.procedure.Champ;
import bf.gov.dgsi.demat.procedure.Champ.TypeChamp;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.repo.ChampRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureVersionRepository;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/** Le panneau des variables et le bloc « Dans ce modèle » de l'atelier. */
@ExtendWith(MockitoExtension.class)
class ModeleActeAtelierTest {

    @Mock private ProcedureRepository procedures;
    @Mock private ProcedureVersionRepository versions;
    @Mock private OperationRepository operations;
    @Mock private ChampRepository champs;
    @Mock private ChampValeurRepository valeurs;
    @Mock private UtilisateurRepository utilisateurs;
    @Mock private AuditService audit;
    @Mock private ModeleDocumentService documents;

    private final Procedure procedure = new Procedure();
    private final UUID modele = UUID.randomUUID();
    private ModeleActeService service;

    @BeforeEach
    void setUp() {
        service = new ModeleActeService(procedures, versions, operations, champs, valeurs, utilisateurs, audit, documents);
        procedure.setCode("CERT");
        procedure.setLibelle("Certificat de résidence");
        procedure.setOrganisation(new Organisation());
        ProcedureVersion v1 = new ProcedureVersion();
        ProcedureVersion v2 = new ProcedureVersion();
        Operation depotV1 = operation("Dépôt");
        Operation depotV2 = operation("Dépôt de la demande");
        Operation enquete = operation("Enquête");
        lenient().when(procedures.findByCode("CERT")).thenReturn(procedure);
        lenient().when(versions.findByProcedureOrderByVersionNumero(procedure)).thenReturn(List.of(v1, v2));
        lenient().when(operations.findByProcedureVersionOrderByOrdre(v1)).thenReturn(List.of(depotV1));
        lenient().when(operations.findByProcedureVersionOrderByOrdre(v2)).thenReturn(List.of(depotV2, enquete));
        lenient().when(champs.findByOperationOrderByOrdre(depotV1))
                .thenReturn(List.of(champ("QUARTIER", "Ancien libellé"), champ("ANCIEN", "Champ retiré")));
        lenient().when(champs.findByOperationOrderByOrdre(depotV2))
                .thenReturn(List.of(champ("QUARTIER", "Quartier"), champ("PIECE", "Pièce", TypeChamp.FICHIER)));
        lenient().when(champs.findByOperationOrderByOrdre(enquete)).thenReturn(List.of(champ("AVIS", "Avis de l'enquêteur")));
    }

    private static Operation operation(String libelle) {
        Operation o = new Operation();
        o.setLibelle(libelle);
        return o;
    }

    private static Champ champ(String code, String libelle) {
        return champ(code, libelle, TypeChamp.TEXTE);
    }

    private static Champ champ(String code, String libelle, TypeChamp type) {
        Champ c = new Champ();
        c.setCode(code);
        c.setLibelle(libelle);
        c.setTypeChamp(type);
        return c;
    }

    private static List<String> codes(ModeleActeService.Groupe g) {
        return g.variables().stream().map(ModeleActeService.Variable::code).toList();
    }

    @Test
    void sansProcedureAucuneVariableNApparait() {
        // Les variables viennent de la procédure : le modèle s'ouvre depuis sa procédure pour insérer ses champs.
        assertTrue(service.groupes(null).isEmpty());
        assertTrue(service.groupes(" ").isEmpty());
    }

    @Test
    void avecUneProcedureSesChampsSontRegroupesParOperationSansLesFichiers() {
        List<ModeleActeService.Groupe> groupes = service.groupes("cert");

        // Seulement les champs de la procédure : plus de variables fixes dans le panneau.
        assertEquals(List.of("Dépôt de la demande", "Enquête", "Dépôt"),
                groupes.stream().map(ModeleActeService.Groupe::categorie).toList());
        // Le libellé de la version la plus récente l'emporte ; les champs fichier ne sont pas des variables.
        assertEquals(List.of("QUARTIER"), codes(groupes.get(0)));
        assertEquals("Quartier", groupes.get(0).variables().get(0).libelle());
        assertEquals(List.of("AVIS"), codes(groupes.get(1)));
        assertEquals(List.of("ANCIEN"), codes(groupes.get(2)));
    }

    @Test
    void lAnalyseSepareLesCodesConnusDesInconnus() {
        when(documents.variables(modele)).thenReturn(new LinkedHashSet<>(List.of("demandeur", "quartier", "Demandeur", "nom_pere", "PIECE")));

        ModeleActeService.Analyse a = service.analyser(modele, "CERT");

        assertEquals(List.of("demandeur", "QUARTIER"), a.connues().stream().map(ModeleActeService.Variable::code).toList());
        assertEquals(List.of("nom_pere", "PIECE"), a.inconnues());
    }

    @Test
    void sansProcedureLAnalyseUtiliseLesProceduresQuiEmploientLeModele() {
        when(documents.variables(modele)).thenReturn(new LinkedHashSet<>(List.of("date", "AVIS", "inconnu")));
        when(procedures.findByModeleDocumentId(modele)).thenReturn(List.of(procedure));

        ModeleActeService.Analyse a = service.analyser(modele, null);

        assertEquals(List.of("date", "AVIS"), a.connues().stream().map(ModeleActeService.Variable::code).toList());
        assertEquals(List.of("inconnu"), a.inconnues());
    }
}
