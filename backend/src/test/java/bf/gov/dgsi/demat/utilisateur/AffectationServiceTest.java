package bf.gov.dgsi.demat.utilisateur;

import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.organisation.Profil;
import bf.gov.dgsi.demat.organisation.repo.OrganisationRepository;
import bf.gov.dgsi.demat.organisation.repo.ProfilRepository;
import bf.gov.dgsi.demat.service.AuditService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.utilisateur.repo.AffectationRepository;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AffectationServiceTest {

    @Mock private AffectationRepository repository;
    @Mock private UtilisateurRepository utilisateurRepository;
    @Mock private OrganisationRepository organisationRepository;
    @Mock private ProfilRepository profilRepository;
    @Mock private AuditService auditService;
    @Mock private bf.gov.dgsi.demat.security.HabilitationService habilitation;

    private AffectationService service;
    private final AuteurInfo admin = new AuteurInfo("kc-admin", "admin", "AGENT", null, null);
    private Utilisateur utilisateur;
    private Organisation organisation;
    private Profil profil;

    @Mock private bf.gov.dgsi.demat.procedure.repo.OperationIntervenantRepository intervenants;
    @Mock private bf.gov.dgsi.demat.procedure.repo.ProcedureRepository procedures;

    @BeforeEach
    void setUp() {
        service = new AffectationService(repository, utilisateurRepository,
                organisationRepository, profilRepository, auditService, habilitation, intervenants, procedures);
        lenient().when(repository.save(any(Affectation.class))).thenAnswer(inv -> {
            Affectation a = inv.getArgument(0);
            if (a.getId() == null) a.setId(UUID.randomUUID());
            return a;
        });
        utilisateur = new Utilisateur();
        utilisateur.setId(UUID.randomUUID());
        utilisateur.setNom("Awa");
        utilisateur.setTypeUtilisateur(Utilisateur.TypeUtilisateur.AGENT);
        organisation = new Organisation();
        organisation.setId(UUID.randomUUID());
        organisation.setNom("Direction");
        organisation.setActive(true);
        profil = new Profil();
        profil.setId(UUID.randomUUID());
        profil.setCode("INTERVENANT");
        profil.setNom("Intervenant");
        lenient().when(utilisateurRepository.findById(utilisateur.getId())).thenReturn(Optional.of(utilisateur));
        lenient().when(organisationRepository.findById(organisation.getId())).thenReturn(Optional.of(organisation));
        lenient().when(profilRepository.findById(profil.getId())).thenReturn(Optional.of(profil));
    }

    @Test
    void creerUneAffectation() {
        when(repository.findByUtilisateurId(utilisateur.getId())).thenReturn(List.of());

        var vue = service.creer(new AffectationDto.Creation(utilisateur.getId(), organisation.getId(), profil.getId()), admin);
        assertEquals("Awa", vue.utilisateurNom());
        assertEquals("INTERVENANT", vue.profilCode());
        assertTrue(vue.active());
    }

    @Test
    void creerRefuseUnCitoyen() {
        utilisateur.setTypeUtilisateur(Utilisateur.TypeUtilisateur.CITOYEN);
        assertThrows(IllegalStateException.class,
                () -> service.creer(new AffectationDto.Creation(utilisateur.getId(), organisation.getId(), profil.getId()), admin));
    }

    @Test
    void creerRefuseUneOrganisationInactive() {
        organisation.setActive(false);
        assertThrows(IllegalStateException.class,
                () -> service.creer(new AffectationDto.Creation(utilisateur.getId(), organisation.getId(), profil.getId()), admin));
    }

    @Test
    void creerRefuseUnDoublonActif() {
        Affectation a = new Affectation();
        a.setId(UUID.randomUUID());
        a.setUtilisateur(utilisateur);
        a.setOrganisation(organisation);
        a.setProfil(profil);
        a.setActive(true);
        when(repository.findByUtilisateurId(utilisateur.getId())).thenReturn(List.of(a));

        assertThrows(ConflitException.class,
                () -> service.creer(new AffectationDto.Creation(utilisateur.getId(), organisation.getId(), profil.getId()), admin));
    }

    @Test
    void creerReactiveUneAffectationInactive() {
        Affectation a = new Affectation();
        a.setId(UUID.randomUUID());
        a.setUtilisateur(utilisateur);
        a.setOrganisation(organisation);
        a.setProfil(profil);
        a.setActive(false);
        when(repository.findByUtilisateurId(utilisateur.getId())).thenReturn(List.of(a));

        var vue = service.creer(new AffectationDto.Creation(utilisateur.getId(), organisation.getId(), profil.getId()), admin);
        assertTrue(vue.active());
    }

    @Test
    void creerUtilisateurInconnuEchoue() {
        UUID inconnu = UUID.randomUUID();
        when(utilisateurRepository.findById(inconnu)).thenReturn(Optional.empty());
        assertThrows(RessourceIntrouvableException.class,
                () -> service.creer(new AffectationDto.Creation(inconnu, organisation.getId(), profil.getId()), admin));
    }

    @Test
    void creerOrganisationInconnueEchoue() {
        UUID inconnu = UUID.randomUUID();
        when(organisationRepository.findById(inconnu)).thenReturn(Optional.empty());
        assertThrows(RessourceIntrouvableException.class,
                () -> service.creer(new AffectationDto.Creation(utilisateur.getId(), inconnu, profil.getId()), admin));
    }

    @Test
    void creerProfilInconnuEchoue() {
        UUID inconnu = UUID.randomUUID();
        when(profilRepository.findById(inconnu)).thenReturn(Optional.empty());
        assertThrows(RessourceIntrouvableException.class,
                () -> service.creer(new AffectationDto.Creation(utilisateur.getId(), organisation.getId(), inconnu), admin));
    }

    @Test
    void revoquerUneAffectation() {
        Affectation a = new Affectation();
        a.setId(UUID.randomUUID());
        a.setUtilisateur(utilisateur);
        a.setOrganisation(organisation);
        a.setProfil(profil);
        a.setActive(true);
        when(repository.findById(a.getId())).thenReturn(Optional.of(a));

        var vue = service.revoquer(a.getId(), admin);
        assertFalse(vue.active());
    }

    @Test
    void retirerLeRoleDUnAgentEncoreAssocieAUneOperationEchoue() {
        Profil intervenant = new Profil();
        intervenant.setId(UUID.randomUUID());
        intervenant.setCode(Profil.INTERVENANT);
        Affectation a = new Affectation();
        a.setId(UUID.randomUUID());
        a.setUtilisateur(utilisateur);
        a.setOrganisation(organisation);
        a.setProfil(intervenant);
        a.setActive(true);
        when(repository.findById(a.getId())).thenReturn(Optional.of(a));

        var procedure = new bf.gov.dgsi.demat.procedure.Procedure();
        procedure.setLibelle("Certificat");
        var version = new bf.gov.dgsi.demat.procedure.ProcedureVersion();
        version.setProcedure(procedure);
        var operation = new bf.gov.dgsi.demat.procedure.Operation();
        operation.setLibelle("Vérification");
        operation.setProcedureVersion(version);
        var lien = new bf.gov.dgsi.demat.procedure.OperationIntervenant();
        lien.setOperation(operation);
        when(intervenants.findFirstByUtilisateurIdAndOperationProcedureVersionProcedureOrganisationId(
                utilisateur.getId(), organisation.getId())).thenReturn(Optional.of(lien));

        var e = assertThrows(ConflitException.class, () -> service.revoquer(a.getId(), admin));
        assertTrue(e.getMessage().contains("Vérification"));
        assertTrue(a.getActive());
    }

    private Affectation affectation(String code) {
        Profil p = new Profil();
        p.setId(UUID.randomUUID());
        p.setCode(code);
        Affectation a = new Affectation();
        a.setId(UUID.randomUUID());
        a.setUtilisateur(utilisateur);
        a.setOrganisation(organisation);
        a.setProfil(p);
        a.setActive(true);
        when(repository.findById(a.getId())).thenReturn(Optional.of(a));
        lenient().when(repository.findByUtilisateurIdAndActiveTrue(utilisateur.getId())).thenReturn(List.of(a));
        return a;
    }

    @Test
    void agentEtAdministrateurSExcluentDansLaMemeOrganisation() {
        for (String[] cas : new String[][] {{Profil.ADMIN_ORGANISATION, Profil.INTERVENANT},
                {Profil.INTERVENANT, Profil.ADMIN_ORGANISATION}}) {
            Affectation ancienne = affectation(cas[0]);
            Profil nouveau = new Profil();
            nouveau.setId(UUID.randomUUID());
            nouveau.setCode(cas[1]);
            when(profilRepository.findById(nouveau.getId())).thenReturn(Optional.of(nouveau));

            var vue = service.creer(new AffectationDto.Creation(
                    utilisateur.getId(), organisation.getId(), nouveau.getId()), admin);

            assertTrue(vue.active());
            assertFalse(ancienne.getActive());
        }
    }

    @Test
    void leRoleDeManagerSeRetireSeulementSansProcedure() {
        Affectation a = affectation(Profil.RESPONSABLE_PROCEDURE);
        var procedure = new bf.gov.dgsi.demat.procedure.Procedure();
        procedure.setLibelle("Certificat");
        procedure.setOrganisation(organisation);
        when(procedures.findByResponsableId(utilisateur.getId())).thenReturn(List.of(procedure), List.of());

        var e = assertThrows(ConflitException.class, () -> service.revoquer(a.getId(), admin));
        assertTrue(e.getMessage().contains("Certificat"));
        assertTrue(a.getActive());

        assertFalse(service.revoquer(a.getId(), admin).active());
    }

    @Test
    void associerUnAdministrateurCommeAgentEstRefuse() {
        utilisateur.setActif(true);
        lenient().when(habilitation.possedeProfil(utilisateur.getId(), organisation, Profil.ADMIN_ORGANISATION)).thenReturn(true);
        assertThrows(ConflitException.class,
                () -> service.donnerSiAbsent(utilisateur, organisation, Profil.INTERVENANT, admin));
    }

    @Test
    void revoquerInconnueEchoue() {
        UUID inconnu = UUID.randomUUID();
        when(repository.findById(inconnu)).thenReturn(Optional.empty());
        assertThrows(RessourceIntrouvableException.class, () -> service.revoquer(inconnu, admin));
    }

    @Test
    void nommerDonneLeProfilUneSeuleFois() {
        utilisateur.setActif(true);
        lenient().when(profilRepository.findByCode("INTERVENANT")).thenReturn(profil);
        lenient().when(repository.findByUtilisateurId(utilisateur.getId())).thenReturn(List.of());
        lenient().when(habilitation.possedeProfil(utilisateur.getId(), organisation, "INTERVENANT"))
                .thenReturn(false, true);

        service.donnerSiAbsent(utilisateur, organisation, "INTERVENANT", admin);
        service.donnerSiAbsent(utilisateur, organisation, "INTERVENANT", admin);

        verify(repository, org.mockito.Mockito.times(1)).save(any(Affectation.class));
    }

    @Test
    void nommerUnCompteDesactiveEstRefuse() {
        utilisateur.setActif(false);
        assertThrows(IllegalStateException.class,
                () -> service.donnerSiAbsent(utilisateur, organisation, "INTERVENANT", admin));
    }
}
