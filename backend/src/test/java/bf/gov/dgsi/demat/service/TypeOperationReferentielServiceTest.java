package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeOperationCreation;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeOperationModification;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeOperationVue;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.TypeOperationReferentiel;
import bf.gov.dgsi.demat.procedure.repo.TypeOperationReferentielRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TypeOperationReferentielServiceTest {

    @Mock private TypeOperationReferentielRepository repository;
    @Mock private AuditService auditService;

    private TypeOperationReferentielService service;

    private final AuteurInfo admin = new AuteurInfo("kc-1", "admin", "ADMIN", null, null);

    @BeforeEach
    void setUp() {
        service = new TypeOperationReferentielService(repository, auditService);
        lenient().when(repository.save(any(TypeOperationReferentiel.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private static TypeOperationReferentiel type(String code, String nom, boolean actif) {
        TypeOperationReferentiel t = new TypeOperationReferentiel(code, nom);
        t.setActif(actif);
        return t;
    }

    @Test
    void listerRetourneLesTypesTriesParNom() {
        lenient().when(repository.findAllByOrderByNomAsc()).thenReturn(List.of(
                type("SAISIE", "Saisie", true),
                type("VALIDATION", "Validation", true),
                type("EXTERNE", "Étape externe", false)
        ));
        List<TypeOperationVue> vues = service.lister();
        assertEquals(3, vues.size());
        assertEquals("SAISIE", vues.get(0).code());
        assertTrue(vues.get(0).active());
        assertFalse(vues.get(2).active());
    }

    @Test
    void consulterTypeInconnuEchoue() {
        lenient().when(repository.findById("XX")).thenReturn(Optional.empty());
        assertThrows(RessourceIntrouvableException.class, () -> service.consulter("XX"));
    }

    @Test
    void creerNormaliseLeCodeEnMajuscules() {
        lenient().when(repository.existsById("CREATION")).thenReturn(false);
        lenient().when(repository.existsByNomIgnoreCase("Création")).thenReturn(false);

        TypeOperationVue vue = service.creer(
                new TypeOperationCreation("creation", "Création"), admin);

        assertEquals("CREATION", vue.code());
        assertEquals("Création", vue.nom());
        assertTrue(vue.active());
        verify(auditService).enregistrerSucces(eq("TYPE_OPERATION"), any(UUID.class), eq("CREATION"),
                isNull(), any(), eq(admin));
    }

    @Test
    void creerRefuseUnCodeDejaPris() {
        lenient().when(repository.existsById("SAISIE")).thenReturn(true);
        assertThrows(ConflitException.class, () -> service.creer(
                new TypeOperationCreation("saisie", "Saisie bis"), admin));
    }

    @Test
    void creerRefuseUnNomDejaPrisInsensiblementALaCasse() {
        lenient().when(repository.existsById("SAISIE2")).thenReturn(false);
        lenient().when(repository.existsByNomIgnoreCase("Saisie")).thenReturn(true);
        assertThrows(ConflitException.class, () -> service.creer(
                new TypeOperationCreation("saisie2", "Saisie"), admin));
    }

    @Test
    void modifierChangeNomEtActifEtAudite() {
        TypeOperationReferentiel t = type("SAISIE", "Saisie", true);
        lenient().when(repository.findById("SAISIE")).thenReturn(Optional.of(t));
        lenient().when(repository.findByNomIgnoreCase("Saisie actualisée")).thenReturn(Optional.empty());

        TypeOperationVue v = service.modifier("saisie",
                new TypeOperationModification("Saisie actualisée", false), admin);

        assertEquals("Saisie actualisée", v.nom());
        assertFalse(v.active());
        verify(auditService).enregistrerSucces(eq("TYPE_OPERATION"), any(UUID.class), eq("MODIFICATION"),
                any(), any(), eq(admin));
    }

    @Test
    void modifierPeutGarderSonPropreNom() {
        TypeOperationReferentiel t = type("SAISIE", "Saisie", true);
        lenient().when(repository.findById("SAISIE")).thenReturn(Optional.of(t));
        lenient().when(repository.findByNomIgnoreCase("Saisie")).thenReturn(Optional.of(t));

        TypeOperationVue v = service.modifier("SAISIE",
                new TypeOperationModification("Saisie", false), admin);
        assertFalse(v.active());
    }

    @Test
    void modifierRefuseUnNomPrisParUnAutre() {
        TypeOperationReferentiel t = type("SAISIE", "Saisie", true);
        TypeOperationReferentiel autre = type("VALIDATION", "Validation", true);
        lenient().when(repository.findById("SAISIE")).thenReturn(Optional.of(t));
        lenient().when(repository.findByNomIgnoreCase("Validation")).thenReturn(Optional.of(autre));

        assertThrows(ConflitException.class, () -> service.modifier("SAISIE",
                new TypeOperationModification("Validation", true), admin));
    }

    @Test
    void modifierTypeInconnuEchoue() {
        lenient().when(repository.findById("XX")).thenReturn(Optional.empty());
        assertThrows(RessourceIntrouvableException.class, () -> service.modifier("XX",
                new TypeOperationModification("X", true), admin));
    }
}
