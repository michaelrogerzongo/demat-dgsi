package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.DecisionOperation;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dto.TableauDeBordDto;
import bf.gov.dgsi.demat.dto.TableauDeBordDto.Compteurs;
import bf.gov.dgsi.demat.dto.TableauDeBordDto.LigneAgent;
import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.organisation.Profil;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.OperationIntervenant;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.utilisateur.Affectation;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Les chiffres, et surtout le cloisonnement : personne ne voit ceux d'une autre organisation. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TableauDeBordServiceIntegrationTest {

    @Autowired private TableauDeBordService service;
    @Autowired private EntityManager em;

    private final String suffixe = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    private Organisation direction;
    private Organisation autre;
    private Utilisateur admin;
    private Utilisateur manager;
    private Utilisateur agent;
    private Utilisateur libre;
    private Procedure permis;
    private Procedure ailleurs;

    @BeforeEach
    void preparer() {
        direction = organisation("Direction " + suffixe, null);
        Organisation bureau = organisation("Bureau " + suffixe, direction);
        autre = organisation("Autre " + suffixe, null);
        admin = utilisateur("Admin");
        manager = utilisateur("Manager");
        agent = utilisateur("Agent");
        libre = utilisateur("Libre");
        affecter(admin, direction, Profil.ADMIN_ORGANISATION);
        affecter(manager, bureau, Profil.RESPONSABLE_PROCEDURE);
        affecter(agent, bureau, Profil.INTERVENANT);
        affecter(libre, bureau, Profil.INTERVENANT);

        permis = procedure("PERMIS", bureau, manager);
        Operation verification = operation(permis, agent, libre);
        // En retard, pris par l'agent ; à l'heure, libre ; complément demandé ; terminés ; brouillon et annulé ignorés
        etape(dossier(permis, StatutDossier.EN_COURS), verification, agent, -3, null);
        etape(dossier(permis, StatutDossier.SOUMIS), verification, null, 5, null);
        etape(dossier(permis, StatutDossier.EN_ATTENTE_COMPLEMENT), verification, agent, -9, DecisionOperation.COMPLEMENT_DEMANDE);
        etape(dossier(permis, StatutDossier.ACCEPTE), verification, agent, 2, DecisionOperation.VALIDE);
        dossier(permis, StatutDossier.REFUSE);
        dossier(permis, StatutDossier.BROUILLON);
        dossier(permis, StatutDossier.ANNULE);

        ailleurs = procedure("AILLEURS", autre, null);
        dossier(ailleurs, StatutDossier.EN_COURS);
        em.flush();
        em.clear();
    }

    @AfterEach
    void nettoyer() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void lAdministrateurVoitSonOrganisationEtSesServicesMaisPasLesAutres() {
        TableauDeBordDto t = lire(admin, "ROLE_AGENT");
        assertThat(t.plateforme()).isNull();
        assertThat(t.pilotage().total()).isEqualTo(new Compteurs(3, 1, 1, 1));
        assertThat(t.pilotage().procedures()).extracting(TableauDeBordDto.LigneProcedure::code)
                .containsExactly(permis.getCode());
        assertThat(t.pilotage().etapes()).isEmpty();
        assertThat(t.pilotage().agents()).isEmpty();
    }

    @Test
    void leManagerVoitLesEtapesEtLaChargeDeSesAgents() {
        TableauDeBordDto t = lire(manager, "ROLE_AGENT");
        assertThat(t.pilotage().total()).isEqualTo(new Compteurs(3, 1, 1, 1));
        assertThat(t.pilotage().etapes()).singleElement().satisfies(e -> {
            assertThat(e.enAttente()).isEqualTo(2);
            assertThat(e.enRetard()).isEqualTo(1);
            assertThat(e.joursPlusAncien()).isEqualTo(10);
        });
        assertThat(t.pilotage().agents()).containsExactly(
                new LigneAgent(agent.getNom(), 1, 1), new LigneAgent(libre.getNom(), 0, 0));
    }

    @Test
    void lesDepotsSontComptesParJourSurTrenteJoursEtDansLePerimetre() {
        var jours = lire(manager, "ROLE_AGENT").pilotage().depots();
        assertThat(jours).hasSize(TableauDeBordService.JOURS);
        assertThat(jours.get(TableauDeBordService.JOURS - 1).date()).isEqualTo(LocalDate.now(java.time.ZoneOffset.UTC));
        // Le brouillon n'a pas de date de dépôt ; le dossier de l'autre organisation n'est pas compté.
        assertThat(jours.get(TableauDeBordService.JOURS - 1).nombre()).isEqualTo(6);
        assertThat(jours.stream().mapToLong(TableauDeBordDto.Jour::nombre).sum()).isEqualTo(6);
    }

    @Test
    void lAgentVoitSeulementCeQuIlATraiteCeMois() {
        TableauDeBordDto t = lire(agent, "ROLE_AGENT");
        assertThat(t.plateforme()).isNull();
        assertThat(t.pilotage()).isNull();
        assertThat(t.traitesCeMois()).isEqualTo(2);
        assertThat(t.traitesParJour()).hasSize(TableauDeBordService.JOURS);
        assertThat(t.traitesParJour().get(TableauDeBordService.JOURS - 1).nombre()).isEqualTo(2);
        assertThat(lire(libre, "ROLE_AGENT").traitesCeMois()).isZero();
    }

    @Test
    void leSuperAdministrateurVoitLaPlateformeEtLesAlertes() {
        Utilisateur chef = utilisateur("Super");
        em.flush();
        TableauDeBordDto avant = lire(chef, "ROLE_SUPER_ADMIN");
        utilisateur("Sans role");
        procedure("ORPHELINE", null, null);
        em.flush();
        TableauDeBordDto apres = lire(chef, "ROLE_SUPER_ADMIN");

        assertThat(apres.pilotage()).isNull();
        assertThat(apres.plateforme().etats().enCours()).isGreaterThanOrEqualTo(4);
        assertThat(apres.plateforme().etats().enRetard()).isGreaterThanOrEqualTo(1);
        assertThat(apres.plateforme().depots().get(TableauDeBordService.JOURS - 1).nombre()).isGreaterThanOrEqualTo(7);
        assertThat(apres.plateforme().agentsSansRole()).isEqualTo(avant.plateforme().agentsSansRole() + 1);
        assertThat(apres.plateforme().utilisateurs()).isEqualTo(avant.plateforme().utilisateurs() + 1);
        assertThat(apres.plateforme().sansManager()).extracting(TableauDeBordDto.ProcedureRef::code)
                .contains(ailleurs.getCode()).doesNotContain(permis.getCode(), "ORPHELINE" + suffixe);
        assertThat(apres.plateforme().sansOrganisation()).extracting(TableauDeBordDto.ProcedureRef::code)
                .contains("ORPHELINE" + suffixe);
    }

    // ------------------------------------------------------------ outils

    private TableauDeBordDto lire(Utilisateur u, String role) {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(u.getId().toString(), "", role));
        return service.lire(u.getId().toString());
    }

    private Organisation organisation(String nom, Organisation parent) {
        Organisation o = new Organisation();
        o.setNom(nom);
        o.setParent(parent);
        em.persist(o);
        return o;
    }

    private Utilisateur utilisateur(String nom) {
        Utilisateur u = new Utilisateur();
        u.setId(UUID.randomUUID());
        u.setNom(nom + " " + suffixe);
        u.setTypeUtilisateur(Utilisateur.TypeUtilisateur.AGENT);
        u.setActif(true);
        em.persist(u);
        return u;
    }

    private void affecter(Utilisateur u, Organisation o, String code) {
        Affectation a = new Affectation();
        a.setUtilisateur(u);
        a.setOrganisation(o);
        a.setProfil(em.createQuery("SELECT p FROM Profil p WHERE p.code = :c", Profil.class)
                .setParameter("c", code).getSingleResult());
        em.persist(a);
    }

    private Procedure procedure(String code, Organisation o, Utilisateur responsable) {
        Procedure p = new Procedure();
        p.setCode(code + suffixe);
        p.setLibelle(code);
        p.setOrganisation(o);
        p.setResponsable(responsable);
        em.persist(p);
        ProcedureVersion v = new ProcedureVersion();
        v.setProcedure(p);
        v.setVersionNumero(1);
        v.setLibelle("v1");
        v.setDateDebutValidite(LocalDate.now());
        em.persist(v);
        return p;
    }

    private ProcedureVersion version(Procedure p) {
        return em.createQuery("SELECT v FROM ProcedureVersion v WHERE v.procedure = :p", ProcedureVersion.class)
                .setParameter("p", p).getSingleResult();
    }

    private Operation operation(Procedure p, Utilisateur... agents) {
        Operation op = new Operation();
        op.setProcedureVersion(version(p));
        op.setCode("VERIF");
        op.setLibelle("Vérification");
        op.setTypeOperation("VALIDATION");
        op.setOrdre(1);
        em.persist(op);
        for (Utilisateur u : agents) {
            OperationIntervenant i = new OperationIntervenant();
            i.setOperation(op);
            i.setUtilisateur(u);
            em.persist(i);
        }
        return op;
    }

    private Dossier dossier(Procedure p, StatutDossier statut) {
        Dossier d = new Dossier();
        d.setReference("T-" + UUID.randomUUID().toString().substring(0, 12));
        d.setProcedureVersion(version(p));
        d.setUsagerId("usager-test");
        d.setStatut(statut);
        if (statut != StatutDossier.BROUILLON) d.setDateDepot(Instant.now());
        em.persist(d);
        return d;
    }

    private void etape(Dossier d, Operation op, Utilisateur prisPar, int joursAvantEcheance, DecisionOperation decision) {
        HistoriqueOperation h = new HistoriqueOperation();
        h.setDossier(d);
        h.setOperation(op);
        h.setNumeroOrdre(1);
        h.setArrivee(Instant.now().minus(10, ChronoUnit.DAYS));
        h.setEcheance(Instant.now().plus(joursAvantEcheance, ChronoUnit.DAYS));
        if (prisPar != null) {
            h.setPrisEnChargeParId(prisPar.getId().toString());
            h.setPrisEnChargeParNom(prisPar.getNom());
        }
        if (decision != null) {
            h.setDecision(decision);
            h.setDateDecision(Instant.now());
        }
        em.persist(h);
    }
}
