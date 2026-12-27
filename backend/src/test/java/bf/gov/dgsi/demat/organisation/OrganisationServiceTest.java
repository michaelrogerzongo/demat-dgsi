package bf.gov.dgsi.demat.organisation;

import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.organisation.repo.OrganisationRepository;
import bf.gov.dgsi.demat.service.AuditService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrganisationServiceTest {

    @Mock private OrganisationRepository repository;
    @Mock private AuditService auditService;

    private OrganisationService service;
    private final AuteurInfo admin = new AuteurInfo("kc-admin", "admin", "AGENT", null, null);

    @BeforeEach
    void setUp() {
        service = new OrganisationService(repository, auditService);
        lenient().when(repository.save(any(Organisation.class))).thenAnswer(inv -> {
            Organisation o = inv.getArgument(0);
            if (o.getId() == null) o.setId(UUID.randomUUID());
            return o;
        });
    }

    private Organisation org(String nom, Organisation parent) {
        Organisation o = new Organisation();
        o.setId(UUID.randomUUID());
        o.setNom(nom);
        o.setParent(parent);
        o.setActive(true);
        return o;
    }

    @Test
    void creerSansParent() {
        var vue = service.creer(new OrganisationDto.Creation("Ministère", null), admin);
        assertEquals("Ministère", vue.nom());
        assertNull(vue.parentId());
        assertTrue(vue.active());
        verify(auditService).enregistrerSucces(eq("ORGANISATION"), any(), eq("CREATION"),
                isNull(), any(), eq(admin));
    }

    @Test
    void creerAvecParent() {
        Organisation parent = org("Ministère", null);
        when(repository.findById(parent.getId())).thenReturn(Optional.of(parent));

        var vue = service.creer(new OrganisationDto.Creation("Direction", parent.getId()), admin);
        assertEquals(parent.getId(), vue.parentId());
        assertEquals("Ministère", vue.parentNom());
    }

    @Test
    void creerAvecNomVideEchoue() {
        assertThrows(IllegalArgumentException.class,
                () -> service.creer(new OrganisationDto.Creation("  ", null), admin));
        verify(repository, never()).save(any());
    }

    @Test
    void creerAvecParentInconnuEchoue() {
        UUID inconnu = UUID.randomUUID();
        when(repository.findById(inconnu)).thenReturn(Optional.empty());
        assertThrows(RessourceIntrouvableException.class,
                () -> service.creer(new OrganisationDto.Creation("X", inconnu), admin));
    }

    @Test
    void modifierChangeLeNom() {
        Organisation o = org("Ancien", null);
        when(repository.findById(o.getId())).thenReturn(Optional.of(o));

        var vue = service.modifier(o.getId(), new OrganisationDto.Modification("Nouveau", null), admin);
        assertEquals("Nouveau", vue.nom());
    }

    @Test
    void modifierRefuseEtreSonPropreParent() {
        Organisation o = org("A", null);
        when(repository.findById(o.getId())).thenReturn(Optional.of(o));

        assertThrows(IllegalArgumentException.class,
                () -> service.modifier(o.getId(), new OrganisationDto.Modification("A", o.getId()), admin));
    }

    @Test
    void modifierDetecteLeCycle() {
        Organisation racine = org("Racine", null);
        Organisation fille = org("Fille", racine);
        when(repository.findById(racine.getId())).thenReturn(Optional.of(racine));
        when(repository.findById(fille.getId())).thenReturn(Optional.of(fille));

        assertThrows(ConflitException.class,
                () -> service.modifier(racine.getId(),
                        new OrganisationDto.Modification("Racine", fille.getId()), admin));
    }

    @Test
    void changerActivationIdempotent() {
        Organisation o = org("X", null);
        when(repository.findById(o.getId())).thenReturn(Optional.of(o));

        var vue = service.changerActivation(o.getId(), true, admin);
        assertTrue(vue.active());
        verify(repository, never()).save(any());
    }

    @Test
    void desactiverPuisReactiver() {
        Organisation o = org("X", null);
        when(repository.findById(o.getId())).thenReturn(Optional.of(o));

        assertFalse(service.changerActivation(o.getId(), false, admin).active());
        assertTrue(service.changerActivation(o.getId(), true, admin).active());
    }

    @Test
    void consulterInconnuEchoue() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        assertThrows(RessourceIntrouvableException.class, () -> service.consulter(id));
    }
}
