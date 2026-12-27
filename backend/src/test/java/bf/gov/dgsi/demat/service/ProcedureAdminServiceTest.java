package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dto.ProcedureAdminDto;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProcedureAdminServiceTest {

    @Mock
    private ProcedureRepository procedureRepository;
    @Mock
    private bf.gov.dgsi.demat.procedure.repo.ProcedureVersionRepository versionRepository;
    @Mock
    private bf.gov.dgsi.demat.organisation.repo.OrganisationRepository organisationRepository;
    @Mock
    private AuditService auditService;

    private ProcedureAdminService service;

    private final UUID id = UUID.randomUUID();
    private final AuteurInfo admin = new AuteurInfo("kc-1", "admin", "ADMIN", null, null);

    @BeforeEach
    void setUp() {
        service = new ProcedureAdminService(procedureRepository, auditService,
                versionRepository, organisationRepository, org.mockito.Mockito.mock(ModeleActeService.class));
        lenient().when(procedureRepository.save(any(Procedure.class))).thenAnswer(inv -> {
            Procedure p = inv.getArgument(0);
            if (p.getId() == null) {
                p.setId(id);
            }
            return p;
        });
    }

    private Procedure existante(String code, boolean active) {
        Procedure p = new Procedure();
        p.setId(id);
        p.setCode(code);
        p.setLibelle("Ancien libellé");
        p.setDescription("Ancienne description");
        p.setActive(active);
        when(procedureRepository.findByCode(code)).thenReturn(p);
        return p;
    }

    @Test
    void creerNormaliseLeCodeEtTraceLAction() {
        when(procedureRepository.existsByCode("CASIER_JUD")).thenReturn(false);

        Procedure p = service.creer(new ProcedureAdminDto.Creation(
                " casier_jud ", "  Casier judiciaire ", "  ", null), admin);

        assertEquals("CASIER_JUD", p.getCode());
        assertEquals("Casier judiciaire", p.getLibelle());
        assertNull(p.getDescription());
        assertTrue(p.getActive());
        assertEquals("admin", p.getCreePar());
        verify(auditService).enregistrerSucces(eq("PROCEDURE"), eq(id), eq("CREATION"),
                isNull(), any(), eq(admin));
    }

    @Test
    void creerRefuseUnCodeDejaUtilise() {
        when(procedureRepository.existsByCode("CASIER_JUD")).thenReturn(true);

        assertThrows(ConflitException.class, () -> service.creer(
                new ProcedureAdminDto.Creation("casier_jud", "Casier", null, true), admin));

        verify(procedureRepository, never()).save(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void creerRefuseCodeOuLibelleVide() {
        assertThrows(IllegalArgumentException.class, () -> service.creer(
                new ProcedureAdminDto.Creation(" ", "Casier", null, true), admin));
        assertThrows(IllegalArgumentException.class, () -> service.creer(
                new ProcedureAdminDto.Creation("ABC", "  ", null, true), admin));
        verify(procedureRepository, never()).save(any());
    }

    @Test
    void creerPeutCreerUneProcedureInactive() {
        Procedure p = service.creer(new ProcedureAdminDto.Creation("ABC", "Abc", null, false), admin);
        assertFalse(p.getActive());
    }

    @Test
    void modifierChangeLibelleEtDescriptionMaisJamaisLeCode() {
        Procedure p = existante("ABC", true);

        Procedure m = service.modifier("abc", new ProcedureAdminDto.Modification("Nouveau", "Desc"), admin);

        assertSame(p, m);
        assertEquals("ABC", m.getCode());
        assertEquals("Nouveau", m.getLibelle());
        assertEquals("Desc", m.getDescription());
        assertEquals("admin", m.getModifiePar());
        ArgumentCaptor<String> ancien = ArgumentCaptor.forClass(String.class);
        verify(auditService).enregistrerSucces(eq("PROCEDURE"), eq(id), eq("MODIFICATION"),
                ancien.capture(), any(), eq(admin));
        assertTrue(ancien.getValue().contains("Ancien libellé"));
    }

    @Test
    void modifierUneProcedureInconnueEchoue() {
        when(procedureRepository.findByCode("XYZ")).thenReturn(null);
        assertThrows(RessourceIntrouvableException.class, () -> service.modifier(
                "xyz", new ProcedureAdminDto.Modification("Libellé", null), admin));
        verify(procedureRepository, never()).save(any());
    }

    @Test
    void desactiverPuisReactiver() {
        Procedure p = existante("ABC", true);

        service.changerActivation("ABC", false, admin);
        assertFalse(p.getActive());
        verify(auditService).enregistrerSucces(eq("PROCEDURE"), eq(id), eq("DESACTIVATION"),
                any(), any(), eq(admin));

        service.changerActivation("ABC", true, admin);
        assertTrue(p.getActive());
        verify(auditService).enregistrerSucces(eq("PROCEDURE"), eq(id), eq("ACTIVATION"),
                any(), any(), eq(admin));
    }

    @Test
    void changerActivationVersLEtatActuelNeTraceRien() {
        existante("ABC", true);

        service.changerActivation("ABC", true, admin);

        verify(procedureRepository, never()).save(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void listerTrieParCode() {
        Procedure b = new Procedure();
        b.setCode("B");
        Procedure a = new Procedure();
        a.setCode("A");
        when(procedureRepository.findAll()).thenReturn(List.of(b, a));

        assertEquals(List.of("A", "B"), service.lister().stream().map(Procedure::getCode).toList());
    }

    @Test
    void consulterInconnuEchoue() {
        when(procedureRepository.findByCode("NOPE")).thenReturn(null);
        assertThrows(RessourceIntrouvableException.class, () -> service.consulter("nope"));
    }

    @Test
    void creerOuvreLaVersion0EnBrouillon() {
        when(procedureRepository.existsByCode("ABC")).thenReturn(false);
        Procedure p = service.creer(new ProcedureAdminDto.Creation("ABC", "Abc", null, true), admin);

        ArgumentCaptor<bf.gov.dgsi.demat.procedure.ProcedureVersion> v =
                ArgumentCaptor.forClass(bf.gov.dgsi.demat.procedure.ProcedureVersion.class);
        verify(versionRepository).save(v.capture());
        assertEquals(0, v.getValue().getVersionNumero());
        assertEquals(bf.gov.dgsi.demat.procedure.StatutVersion.BROUILLON, v.getValue().getStatut());
        assertSame(p, v.getValue().getProcedure());
        assertEquals(bf.gov.dgsi.demat.procedure.StatutProcedure.BROUILLON, p.getStatut());
    }
}
