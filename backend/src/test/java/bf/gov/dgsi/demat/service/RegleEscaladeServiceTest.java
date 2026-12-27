package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dto.ReferentielAdminDto.RegleEscaladeCreation;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.RegleEscaladeModification;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.RegleEscaladeVue;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.RegleEscalade;
import bf.gov.dgsi.demat.procedure.RegleEscalade.ActionEscalade;
import bf.gov.dgsi.demat.procedure.RegleEscalade.DestinataireEscalade;
import bf.gov.dgsi.demat.procedure.repo.OperationRepository;
import bf.gov.dgsi.demat.procedure.repo.RegleEscaladeRepository;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RegleEscaladeServiceTest {

    @Mock private RegleEscaladeRepository repository;
    @Mock private OperationRepository operationRepository;
    @Mock private AuditService auditService;

    private RegleEscaladeService service;

    private final AuteurInfo admin = new AuteurInfo("kc-1", "admin", "ADMIN", null, null);

    @BeforeEach
    void setUp() {
        service = new RegleEscaladeService(repository, operationRepository, auditService);
        lenient().when(repository.save(any(RegleEscalade.class))).thenAnswer(inv -> {
            RegleEscalade r = inv.getArgument(0);
            if (r.getId() == null) r.setId(UUID.randomUUID());
            return r;
        });
    }

    private static RegleEscalade regle(String nom, int delai, ActionEscalade action,
                                       DestinataireEscalade dest, boolean active) {
        RegleEscalade r = new RegleEscalade();
        r.setId(UUID.randomUUID());
        r.setNom(nom);
        r.setDelaiDeclenchementJours(delai);
        r.setAction(action);
        r.setDestinataire(dest);
        r.setActive(active);
        return r;
    }

    @Test
    void listerRetourneLesReglesTrieesParNom() {
        lenient().when(repository.findAllByOrderByNomAsc()).thenReturn(List.of(
                regle("Alerte 1 jour", 1, ActionEscalade.ALERTE, DestinataireEscalade.RESPONSABLE_PROCEDURE, true)
        ));
        List<RegleEscaladeVue> vues = service.lister();
        assertEquals(1, vues.size());
        assertEquals("ALERTE", vues.get(0).action());
        assertEquals("RESPONSABLE_PROCEDURE", vues.get(0).destinataire());
    }

    @Test
    void creerValideLesEnumsEtAudite() {
        lenient().when(repository.existsByNomIgnoreCase("Alerte 1 jour")).thenReturn(false);
        RegleEscaladeVue v = service.creer(new RegleEscaladeCreation(
                "Alerte 1 jour", 1, "alerte", "responsable_procedure"), admin);
        assertEquals("ALERTE", v.action());
        assertEquals("RESPONSABLE_PROCEDURE", v.destinataire());
        verify(auditService).enregistrerSucces(eq("REGLE_ESCALADE"), any(UUID.class), eq("CREATION"),
                isNull(), any(), eq(admin));
    }

    @Test
    void creerRefuseUneActionInconnue() {
        lenient().when(repository.existsByNomIgnoreCase("R")).thenReturn(false);
        assertThrows(IllegalArgumentException.class, () -> service.creer(
                new RegleEscaladeCreation("R", 1, "SPAM", "RESPONSABLE_PROCEDURE"), admin));
    }

    @Test
    void creerRefuseUnDestinataireInconnu() {
        lenient().when(repository.existsByNomIgnoreCase("R")).thenReturn(false);
        assertThrows(IllegalArgumentException.class, () -> service.creer(
                new RegleEscaladeCreation("R", 1, "ALERTE", "PERSONNE"), admin));
    }

    @Test
    void creerRefuseUnNomDejaPris() {
        lenient().when(repository.existsByNomIgnoreCase("Alerte 1 jour")).thenReturn(true);
        assertThrows(ConflitException.class, () -> service.creer(
                new RegleEscaladeCreation("Alerte 1 jour", 1, "ALERTE", "RESPONSABLE_PROCEDURE"), admin));
    }

    @Test
    void creerRefuseUnDelaiHorsBornes() {
        lenient().when(repository.existsByNomIgnoreCase("R")).thenReturn(false);
        assertThrows(IllegalArgumentException.class, () -> service.creer(
                new RegleEscaladeCreation("R", 0, "ALERTE", "RESPONSABLE_PROCEDURE"), admin));
        assertThrows(IllegalArgumentException.class, () -> service.creer(
                new RegleEscaladeCreation("R", 500, "ALERTE", "RESPONSABLE_PROCEDURE"), admin));
    }

    @Test
    void modifierChangeEtAudite() {
        RegleEscalade r = regle("Alerte 1 jour", 1, ActionEscalade.ALERTE,
                DestinataireEscalade.RESPONSABLE_PROCEDURE, true);
        lenient().when(repository.findById(r.getId())).thenReturn(Optional.of(r));
        lenient().when(repository.findByNomIgnoreCase("Alerte 2 jours")).thenReturn(Optional.empty());

        RegleEscaladeVue v = service.modifier(r.getId(), new RegleEscaladeModification(
                "Alerte 2 jours", 2, "ESCALADE", "ADMIN_ORGANISATION", false), admin);
        assertEquals("ESCALADE", v.action());
        assertEquals("ADMIN_ORGANISATION", v.destinataire());
        assertEquals(2, v.delaiDeclenchementJours());
        assertFalse(v.active());
        verify(auditService).enregistrerSucces(eq("REGLE_ESCALADE"), eq(r.getId()), eq("MODIFICATION"),
                any(), any(), eq(admin));
    }

    @Test
    void modifierRegleInconnueEchoue() {
        UUID id = UUID.randomUUID();
        lenient().when(repository.findById(id)).thenReturn(Optional.empty());
        assertThrows(RessourceIntrouvableException.class, () -> service.modifier(id,
                new RegleEscaladeModification("X", 1, "ALERTE", "RESPONSABLE_PROCEDURE", true), admin));
    }

    @Test
    void supprimerRefuseSiUtiliseeParUneOperation() {
        RegleEscalade r = regle("Alerte", 1, ActionEscalade.ALERTE,
                DestinataireEscalade.RESPONSABLE_PROCEDURE, true);
        lenient().when(repository.findById(r.getId())).thenReturn(Optional.of(r));
        lenient().when(operationRepository.existsByRegleEscaladeId(r.getId())).thenReturn(true);

        assertThrows(ConflitException.class, () -> service.supprimer(r.getId(), admin));
        verify(repository, never()).delete(any());
    }

    @Test
    void supprimerEffaceSiLibre() {
        RegleEscalade r = regle("Alerte", 1, ActionEscalade.ALERTE,
                DestinataireEscalade.RESPONSABLE_PROCEDURE, true);
        lenient().when(repository.findById(r.getId())).thenReturn(Optional.of(r));
        lenient().when(operationRepository.existsByRegleEscaladeId(r.getId())).thenReturn(false);

        service.supprimer(r.getId(), admin);
        verify(repository).delete(r);
        verify(auditService).enregistrerSucces(eq("REGLE_ESCALADE"), eq(r.getId()), eq("SUPPRESSION"),
                any(), isNull(), eq(admin));
    }
}
