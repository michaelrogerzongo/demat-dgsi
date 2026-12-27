package bf.gov.dgsi.demat.security;

import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.organisation.Profil;
import bf.gov.dgsi.demat.organisation.repo.OrganisationRepository;
import bf.gov.dgsi.demat.organisation.repo.ProfilRepository;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.utilisateur.Affectation;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.utilisateur.repo.AffectationRepository;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/** La cascade du rapport : super administrateur, administrateur d'organisation, manager, agent. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DroitsAdministrationTest {

    @Mock private UtilisateurRepository utilisateurs;
    @Mock private AffectationRepository affectations;
    @Mock private ProcedureRepository procedures;
    @Mock private OrganisationRepository organisations;
    @Mock private ProfilRepository profils;

    private DroitsAdministration droits;
    private final Utilisateur moi = new Utilisateur();
    private final Organisation dgsi = organisation("DGSI", null);
    private final Organisation service = organisation("Service", dgsi);
    private final Organisation autre = organisation("Autre", null);
    private final Procedure procedure = new Procedure();

    @BeforeEach
    void setUp() {
        droits = new DroitsAdministration(utilisateurs, affectations, procedures, organisations, profils);
        moi.setId(UUID.randomUUID());
        moi.setActif(true);
        when(utilisateurs.findById(moi.getId())).thenReturn(Optional.of(moi));
        for (Organisation o : List.of(dgsi, service, autre)) {
            when(organisations.findById(o.getId())).thenReturn(Optional.of(o));
        }
        procedure.setCode("ABC");
        procedure.setOrganisation(service);
        when(procedures.findByCode("ABC")).thenReturn(procedure);
        connecter("ROLE_ADMIN");
    }

    @AfterEach
    void nettoyer() {
        SecurityContextHolder.clearContext();
    }

    private void connecter(String role) {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(moi.getId().toString(), "", role));
    }

    private static Organisation organisation(String nom, Organisation parent) {
        Organisation o = new Organisation();
        o.setId(UUID.randomUUID());
        o.setNom(nom);
        o.setParent(parent);
        return o;
    }

    private void affecter(String code, Organisation o) {
        Affectation a = new Affectation();
        a.setProfil(profil(code));
        a.setOrganisation(o);
        when(affectations.findByUtilisateurIdAndActiveTrue(moi.getId())).thenReturn(List.of(a));
    }

    private Profil profil(String code) {
        Profil p = new Profil();
        p.setId(UUID.randomUUID());
        p.setCode(code);
        when(profils.findById(p.getId())).thenReturn(Optional.of(p));
        return p;
    }

    private boolean peutDonner(String code, Organisation o) {
        return droits.donnerProfil(o.getId(), profil(code).getId());
    }

    @Test
    void sansProfilLeRoleAdminNeDonneRien() {
        assertFalse(droits.voirProcedures());
        assertFalse(droits.voirProcedure("ABC"));
        assertFalse(droits.administreOrganisation(dgsi.getId()));
    }

    @Test
    void leSuperAdminNommeLesAdministrateursMaisNeCreePasDeProcedure() {
        connecter("ROLE_SUPER_ADMIN");
        assertTrue(peutDonner(Profil.ADMIN_ORGANISATION, dgsi));
        assertTrue(peutDonner(Profil.INTERVENANT, dgsi));
        assertFalse(peutDonner(Profil.RESPONSABLE_PROCEDURE, dgsi));
        assertFalse(peutDonner(Profil.SUPER_ADMIN, dgsi));
        assertTrue(droits.voirProcedure("ABC"));
        assertFalse(droits.administreOrganisation(dgsi.getId()));
        assertFalse(droits.configurerProcedure("ABC"));
    }

    @Test
    void lAdministrateurEstLimiteASonOrganisationEtSesFilles() {
        affecter(Profil.ADMIN_ORGANISATION, dgsi);
        assertTrue(droits.administrerProcedure("abc"));
        assertTrue(droits.administreOrganisation(service.getId()));
        assertFalse(droits.administreOrganisation(autre.getId()));
        assertTrue(peutDonner(Profil.RESPONSABLE_PROCEDURE, service));
        assertFalse(peutDonner(Profil.RESPONSABLE_PROCEDURE, autre));
        assertFalse(peutDonner(Profil.ADMIN_ORGANISATION, dgsi));
        assertFalse(droits.configurerProcedure("ABC"));
        procedure.setOrganisation(autre);
        assertFalse(droits.voirProcedure("ABC"));
    }

    @Test
    void leManagerNeConfigureQueSesProcedures() {
        connecter("ROLE_AGENT");
        affecter(Profil.RESPONSABLE_PROCEDURE, dgsi);
        assertFalse(droits.configurerProcedure("ABC"));
        procedure.setResponsable(moi);
        assertTrue(droits.configurerProcedure("ABC"));
        assertFalse(droits.administrerProcedure("ABC"));
        assertEquals(List.of(procedure), droits.proceduresVisibles(List.of(procedure)));
    }

    @Test
    void lAgentNAdministreRien() {
        connecter("ROLE_AGENT");
        affecter(Profil.INTERVENANT, dgsi);
        assertFalse(droits.voirProcedures());
        assertFalse(droits.voirProcedure("ABC"));
    }

    @Test
    void unCompteDesactivePerdSesDroits() {
        affecter(Profil.ADMIN_ORGANISATION, dgsi);
        moi.setActif(false);
        assertFalse(droits.administrerProcedure("ABC"));
    }

    @Test
    void onNeSeGerePasSoiMeme() {
        connecter("ROLE_SUPER_ADMIN");
        assertFalse(droits.gererUtilisateur(moi.getId()));
        assertTrue(droits.gererUtilisateur(UUID.randomUUID()));
    }

    @Test
    void lAdministrateurNeVoitQueLesAgentsDeSonOrganisation() {
        affecter(Profil.ADMIN_ORGANISATION, dgsi);
        when(organisations.findByParentId(dgsi.getId())).thenReturn(List.of(service));
        var deChezMoi = agent(dgsi);
        var duService = agent(service);
        var dAilleurs = agent(autre);
        var sansOrganisation = agent(null);
        var tous = List.of(deChezMoi, duService, dAilleurs, sansOrganisation);

        assertEquals(List.of(deChezMoi, duService), droits.utilisateursVisibles(tous));
        assertFalse(droits.voirUtilisateur(sansOrganisation));
        assertTrue(droits.peutNommer(duService.id()));
        assertFalse(droits.peutNommer(dAilleurs.id()));
        assertFalse(droits.peutNommer(sansOrganisation.id()));
        assertTrue(droits.rattacherProcedure("ABC", dgsi.getId(), deChezMoi.id()));
        assertFalse(droits.rattacherProcedure("ABC", dgsi.getId(), dAilleurs.id()));

        connecter("ROLE_SUPER_ADMIN");
        assertEquals(tous, droits.utilisateursVisibles(tous));
        assertTrue(droits.peutNommer(sansOrganisation.id()));
    }

    private bf.gov.dgsi.demat.utilisateur.UtilisateurDto.Vue agent(Organisation o) {
        UUID id = UUID.randomUUID();
        var vue = org.mockito.Mockito.mock(bf.gov.dgsi.demat.utilisateur.UtilisateurDto.Vue.class);
        when(vue.id()).thenReturn(id);
        when(vue.typeUtilisateur()).thenReturn("AGENT");
        when(vue.affectations()).thenReturn(o == null ? List.of() : List.of(
                new bf.gov.dgsi.demat.utilisateur.UtilisateurDto.AffectationVue(UUID.randomUUID(), o.getId(),
                        o.getNom(), UUID.randomUUID(), Profil.INTERVENANT, "Agent", true)));
        if (o != null) {
            Affectation a = new Affectation();
            a.setOrganisation(o);
            when(affectations.findByUtilisateurIdAndActiveTrue(id)).thenReturn(List.of(a));
        }
        return vue;
    }
}
