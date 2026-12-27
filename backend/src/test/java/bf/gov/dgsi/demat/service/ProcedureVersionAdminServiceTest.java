package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.repo.DossierVersionUsageRepository;
import bf.gov.dgsi.demat.dto.ProcedureVersionAdminDto;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Champ;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.document.TypeDocument;
import bf.gov.dgsi.demat.procedure.StatutVersion;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.procedure.OperationDocumentExige;
import bf.gov.dgsi.demat.procedure.OperationIntervenant;
import bf.gov.dgsi.demat.procedure.repo.ChampRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationDocumentExigeRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationIntervenantRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureVersionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProcedureVersionAdminServiceTest {

    @Mock
    private ProcedureRepository procedureRepository;
    @Mock
    private ProcedureVersionRepository versionRepository;
    @Mock
    private OperationRepository operationRepository;
    @Mock
    private ChampRepository champRepository;
    @Mock
    private DossierVersionUsageRepository usageRepository;
    @Mock
    private AuditService auditService;
    @Mock
    private OperationIntervenantRepository intervenantRepository;
    @Mock
    private OperationDocumentExigeRepository documentExigeRepository;

    private ProcedureVersionAdminService service;
    private Procedure procedure;

    @BeforeEach
    void preparer() {
        service = new ProcedureVersionAdminService(procedureRepository, versionRepository,
                operationRepository, champRepository, usageRepository, auditService,
                intervenantRepository, documentExigeRepository, org.mockito.Mockito.mock(ModeleActeService.class));
        procedure = new Procedure();
        procedure.setId(UUID.randomUUID());
        procedure.setCode("CASIER_JUD");
        procedure.setLibelle("Casier judiciaire");
        when(procedureRepository.findByCode("CASIER_JUD")).thenReturn(procedure);
        when(versionRepository.save(any(ProcedureVersion.class))).thenAnswer(i -> i.getArgument(0));
        when(operationRepository.save(any(Operation.class))).thenAnswer(i -> i.getArgument(0));
        when(champRepository.save(any(Champ.class))).thenAnswer(i -> i.getArgument(0));
        when(intervenantRepository.save(any(OperationIntervenant.class))).thenAnswer(i -> i.getArgument(0));
        when(documentExigeRepository.save(any(OperationDocumentExige.class))).thenAnswer(i -> i.getArgument(0));
        // Par defaut : aucun intervenant / document dans la version precedente
        // (les tests qui veulent tester la copie overrideront ces stubs).
        when(intervenantRepository.findByOperationId(any(UUID.class))).thenReturn(List.of());
        when(documentExigeRepository.findByOperationId(any(UUID.class))).thenReturn(List.of());
    }

    // ---- outils ----------------------------------------------------------

    private ProcedureVersion version(int numero, boolean active) {
        ProcedureVersion v = new ProcedureVersion();
        v.setId(UUID.randomUUID());
        v.setProcedure(procedure);
        v.setVersionNumero(numero);
        v.setLibelle("Version " + numero);
        v.setDateDebutValidite(LocalDate.of(2026, 1, 1));
        v.setStatut(active ? StatutVersion.EN_VIGUEUR : StatutVersion.BROUILLON);
        return v;
    }

    private Operation operation(ProcedureVersion v, String code, int ordre) {
        Operation o = new Operation();
        o.setId(UUID.randomUUID());
        o.setProcedureVersion(v);
        o.setCode(code);
        o.setLibelle("Opération " + code);
        o.setOrdre(ordre);
        return o;
    }

    private Champ champ(Operation o, String code) {
        Champ c = new Champ();
        c.setId(UUID.randomUUID());
        c.setOperation(o);
        c.setCode(code);
        c.setLibelle("Champ " + code);
        c.setTypeChamp(Champ.TypeChamp.TEXTE);
        c.setOrdre(1);
        c.setEstObligatoire(true);
        return c;
    }

    private void donnerVersions(ProcedureVersion... versions) {
        when(versionRepository.findByProcedureOrderByVersionNumero(procedure)).thenReturn(List.of(versions));
        for (ProcedureVersion v : versions) {
            when(versionRepository.findByProcedureAndVersionNumero(procedure, v.getVersionNumero()))
                    .thenReturn(v);
        }
    }

    private ProcedureVersionAdminDto.Creation creation() {
        return new ProcedureVersionAdminDto.Creation("Nouvelle règle", "Description",
                LocalDate.of(2027, 1, 1), null);
    }

    // ---- création --------------------------------------------------------

    @Test
    void creerCopieLesOperationsEtLesChampsDeLaVersionPrecedente() {
        ProcedureVersion v1 = version(1, true);
        Operation op1 = operation(v1, "SAISIE_DEMANDE", 1);
        Operation op2 = operation(v1, "DECISION", 2);
        Champ nom = champ(op1, "NOM");
        donnerVersions(v1);
        when(operationRepository.findByProcedureVersionOrderByOrdre(v1)).thenReturn(List.of(op1, op2));
        when(champRepository.findByOperationOrderByOrdre(op1)).thenReturn(List.of(nom));
        when(champRepository.findByOperationOrderByOrdre(op2)).thenReturn(List.of());

        ProcedureVersionAdminDto.Vue vue = service.creer("casier_jud", creation(), null);

        assertEquals(2, vue.versionNumero());
        assertEquals(StatutVersion.BROUILLON, vue.statut());
        assertFalse(vue.utilisee());
        assertEquals(2, vue.nombreOperations());

        ArgumentCaptor<Operation> operations = ArgumentCaptor.forClass(Operation.class);
        verify(operationRepository, times(2)).save(operations.capture());
        for (Operation copie : operations.getAllValues()) {
            assertNotSame(op1, copie);
            assertNotSame(op2, copie);
            assertEquals(2, copie.getProcedureVersion().getVersionNumero());
        }
        assertEquals("SAISIE_DEMANDE", operations.getAllValues().get(0).getCode());

        ArgumentCaptor<Champ> champs = ArgumentCaptor.forClass(Champ.class);
        verify(champRepository).save(champs.capture());
        assertEquals("NOM", champs.getValue().getCode());
        assertSame(operations.getAllValues().get(0), champs.getValue().getOperation());

        // la version source n'a pas bougé
        assertSame(v1, op1.getProcedureVersion());
        assertSame(op1, nom.getOperation());
    }

    @Test
    void creerCopieLesIntervenantsEtDocumentsExigesDeLaVersionPrecedente() {
        ProcedureVersion v1 = version(1, true);
        Operation op1 = operation(v1, "DEPOT", 1);
        donnerVersions(v1);
        when(operationRepository.findByProcedureVersionOrderByOrdre(v1)).thenReturn(List.of(op1));
        when(champRepository.findByOperationOrderByOrdre(op1)).thenReturn(List.of());

        Utilisateur agent = new Utilisateur();
        agent.setId(UUID.randomUUID());
        agent.setNom("Awa Traoré");
        OperationIntervenant oi = new OperationIntervenant();
        oi.setId(UUID.randomUUID());
        oi.setOperation(op1);
        oi.setUtilisateur(agent);

        TypeDocument typeDoc = new TypeDocument();
        typeDoc.setId(UUID.randomUUID());
        typeDoc.setNom("Acte de naissance");
        OperationDocumentExige ode = new OperationDocumentExige();
        ode.setId(UUID.randomUUID());
        ode.setOperation(op1);
        ode.setTypeDocument(typeDoc);

        when(intervenantRepository.findByOperationId(op1.getId())).thenReturn(List.of(oi));
        when(documentExigeRepository.findByOperationId(op1.getId())).thenReturn(List.of(ode));

        service.creer("CASIER_JUD", creation(), null);

        // 1 intervenant copie sur la nouvelle operation
        ArgumentCaptor<OperationIntervenant> capOi = ArgumentCaptor.forClass(OperationIntervenant.class);
        verify(intervenantRepository).save(capOi.capture());
        OperationIntervenant copieOi = capOi.getValue();
        assertNotSame(oi, copieOi);
        assertSame(agent, copieOi.getUtilisateur());
        assertEquals(2, copieOi.getOperation().getProcedureVersion().getVersionNumero());

        // 1 document exige copie sur la nouvelle operation
        ArgumentCaptor<OperationDocumentExige> capOde = ArgumentCaptor.forClass(OperationDocumentExige.class);
        verify(documentExigeRepository).save(capOde.capture());
        OperationDocumentExige copieOde = capOde.getValue();
        assertNotSame(ode, copieOde);
        assertSame(typeDoc, copieOde.getTypeDocument());
        assertEquals(2, copieOde.getOperation().getProcedureVersion().getVersionNumero());
    }

    @Test
    void creerLaPremiereVersionSansRienCopier() {
        donnerVersions();

        ProcedureVersionAdminDto.Vue vue = service.creer("CASIER_JUD", creation(), null);

        assertEquals(0, vue.versionNumero());
        assertEquals(0, vue.nombreOperations());
        assertEquals(StatutVersion.BROUILLON, vue.statut());
        verify(operationRepository, never()).save(any(Operation.class));
        verify(champRepository, never()).save(any(Champ.class));
    }

    @Test
    void creerRefuseUneProcedureInconnue() {
        assertThrows(RessourceIntrouvableException.class,
                () -> service.creer("INCONNUE", creation(), null));
        verify(versionRepository, never()).save(any(ProcedureVersion.class));
    }

    @Test
    void creerRefuseUneDateDeFinAvantLaDateDeDebut() {
        donnerVersions();
        ProcedureVersionAdminDto.Creation incoherente = new ProcedureVersionAdminDto.Creation(
                "Règle", null, LocalDate.of(2027, 6, 1), LocalDate.of(2027, 1, 1));

        assertThrows(IllegalArgumentException.class, () -> service.creer("CASIER_JUD", incoherente, null));
        verify(versionRepository, never()).save(any(ProcedureVersion.class));
    }

    // ---- modification ----------------------------------------------------

    @Test
    void modifierEstRefuseQuandLaVersionEstUtilisee() {
        ProcedureVersion v1 = version(1, true);
        donnerVersions(v1);
        when(usageRepository.existsByProcedureVersionId(v1.getId())).thenReturn(true);

        assertThrows(ConflitException.class, () -> service.modifier("CASIER_JUD", 1,
                new ProcedureVersionAdminDto.Modification("Autre libellé", null,
                        LocalDate.of(2026, 1, 1), null), null));
        verify(versionRepository, never()).save(any(ProcedureVersion.class));
        assertEquals("Version 1", v1.getLibelle());
    }

    @Test
    void modifierMetAJourUneVersionNonUtilisee() {
        ProcedureVersion v1 = version(1, false);
        donnerVersions(v1);

        ProcedureVersionAdminDto.Vue vue = service.modifier("CASIER_JUD", 1,
                new ProcedureVersionAdminDto.Modification("  Libellé corrigé  ", "Texte",
                        LocalDate.of(2026, 2, 1), LocalDate.of(2026, 12, 31)), null);

        assertEquals("Libellé corrigé", vue.libelle());
        assertEquals("Libellé corrigé", v1.getLibelle());
        assertEquals(LocalDate.of(2026, 12, 31), v1.getDateFinValidite());
        verify(versionRepository).save(v1);
    }

    // ---- activation ------------------------------------------------------

    @Test
    void activerUneVersionDesactiveLesAutres() {
        ProcedureVersion v1 = version(1, true);
        ProcedureVersion v2 = version(2, false);
        donnerVersions(v1, v2);

        ProcedureVersionAdminDto.Vue vue = service.changerActivation("CASIER_JUD", 2, true, null);

        assertEquals(StatutVersion.EN_VIGUEUR, vue.statut());
        assertEquals(StatutVersion.EN_VIGUEUR, v2.getStatut());
        assertEquals(StatutVersion.REMPLACEE, v1.getStatut());
    }

    @Test
    void activerUneVersionDejaActiveNeFaitRien() {
        ProcedureVersion v1 = version(1, true);
        donnerVersions(v1);

        service.changerActivation("CASIER_JUD", 1, true, null);

        verify(versionRepository, never()).save(any(ProcedureVersion.class));
        verifyNoInteractions(auditService);
    }

    @Test
    void desactiverUneVersionLaPasseARemplacee() {
        ProcedureVersion v1 = version(1, true);
        donnerVersions(v1);

        ProcedureVersionAdminDto.Vue vue = service.changerActivation("CASIER_JUD", 1, false, null);

        assertEquals(StatutVersion.REMPLACEE, vue.statut());
        assertEquals(StatutVersion.REMPLACEE, v1.getStatut());
        verify(versionRepository).save(v1);
    }

    @Test
    void desactiverUneVersionBrouillonEstRefuse() {
        ProcedureVersion v1 = version(1, false);
        donnerVersions(v1);

        assertThrows(IllegalStateException.class,
                () -> service.changerActivation("CASIER_JUD", 1, false, null));
        verify(versionRepository, never()).save(any(ProcedureVersion.class));
    }

    @Test
    void modifierUneVersionRemplaceeEstRefuse() {
        ProcedureVersion v1 = version(1, true);
        v1.setStatut(StatutVersion.REMPLACEE);
        donnerVersions(v1);

        assertThrows(ConflitException.class, () -> service.modifier("CASIER_JUD", 1,
                new ProcedureVersionAdminDto.Modification("Autre", null,
                        LocalDate.of(2026, 1, 1), null), null));
        verify(versionRepository, never()).save(any(ProcedureVersion.class));
    }

    // ---- champs de publication -------------------------------------------------

    @Test
    void vueExposeLaDatePublicationEtLeModeleDocumentFinal() {
        ProcedureVersion v1 = version(1, false);
        Instant datePub = Instant.parse("2026-12-01T10:00:00Z");
        v1.setDatePublication(datePub);
        v1.setModeleDocumentFinal("modele_casier_v1.docx");
        donnerVersions(v1);

        ProcedureVersionAdminDto.Vue vue = service.consulter("CASIER_JUD", 1);

        assertEquals(datePub, vue.datePublication());
        assertEquals("modele_casier_v1.docx", vue.modeleDocumentFinal());
    }

    @Test
    void ouvrirBrouillonCreeLaVersionSuivanteSansToucherLaVersionEnVigueur() {
        ProcedureVersion v0 = version(0, true);
        donnerVersions(v0);

        ProcedureVersionAdminDto.Vue vue = service.ouvrirBrouillon("CASIER_JUD", null);

        assertEquals(1, vue.versionNumero());
        assertEquals(StatutVersion.BROUILLON, vue.statut());
        assertEquals(StatutVersion.EN_VIGUEUR, v0.getStatut());
    }

    @Test
    void ouvrirBrouillonReprendCeluiQuiExiste() {
        donnerVersions(version(0, true), version(1, false));

        assertEquals(1, service.ouvrirBrouillon("CASIER_JUD", null).versionNumero());
        verify(versionRepository, never()).save(any(ProcedureVersion.class));
    }

    @Test
    void unSeulBrouillonALaFois() {
        donnerVersions(version(0, true), version(1, false));
        assertThrows(bf.gov.dgsi.demat.exception.ConflitException.class,
                () -> service.creer("CASIER_JUD", creation(), null));
    }
}
