package bf.gov.dgsi.demat.security;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.organisation.Profil;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.repo.OperationIntervenantRepository;
import bf.gov.dgsi.demat.utilisateur.Affectation;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class HabilitationServiceTest {

    @Mock private UtilisateurRepository utilisateurs;
    @Mock private AffectationRepository affectations;
    @Mock private OperationIntervenantRepository intervenants;

    private HabilitationService service;
    private final Utilisateur awa = new Utilisateur();
    private final Organisation ministere = organisation("Ministère", null);
    private final Organisation dgsi = organisation("DGSI", ministere);
    private final Procedure procedure = new Procedure();
    private final Operation verification = new Operation();
    private final Dossier dossier = new Dossier();
    private String awaId;

    @BeforeEach
    void setUp() {
        service = new HabilitationService(utilisateurs, affectations, intervenants);
        awa.setId(UUID.randomUUID());
        awa.setNom("Awa");
        awa.setActif(true);
        awaId = awa.getId().toString();
        procedure.setOrganisation(dgsi);
        ProcedureVersion version = new ProcedureVersion();
        version.setProcedure(procedure);
        verification.setId(UUID.randomUUID());
        dossier.setProcedureVersion(version);
        dossier.setUsagerId("citoyen");
        dossier.setOperationCourante(verification);
        lenient().when(utilisateurs.findById(awa.getId())).thenReturn(Optional.of(awa));
    }

    private static Organisation organisation(String nom, Organisation parent) {
        Organisation o = new Organisation();
        o.setId(UUID.randomUUID());
        o.setNom(nom);
        o.setParent(parent);
        return o;
    }

    private void designer() {
        lenient().when(intervenants.existsByOperationIdAndUtilisateurId(verification.getId(), awa.getId()))
                .thenReturn(true);
    }

    private void affecter(String code, Organisation organisation) {
        Profil profil = new Profil();
        profil.setCode(code);
        Affectation a = new Affectation();
        a.setProfil(profil);
        a.setOrganisation(organisation);
        lenient().when(affectations.findByUtilisateurIdAndActiveTrue(awa.getId())).thenReturn(List.of(a));
    }

    private void refuseIntervenant() {
        assertThrows(HabilitationException.class,
                () -> service.exigerIntervenant(dossier, verification, awaId));
    }

    @Test
    void intervenantDesigneAvecProfilEstAccepte() {
        designer();
        affecter(Profil.INTERVENANT, dgsi);
        assertDoesNotThrow(() -> service.exigerIntervenant(dossier, verification, awaId));
    }

    @Test
    void profilDansOrganisationParenteEstAccepte() {
        designer();
        affecter(Profil.INTERVENANT, ministere);
        assertDoesNotThrow(() -> service.exigerIntervenant(dossier, verification, awaId));
    }

    @Test
    void agentNonDesigneEstRefuse() {
        affecter(Profil.INTERVENANT, dgsi);
        refuseIntervenant();
    }

    @Test
    void designationSansProfilEstRefusee() {
        designer();
        refuseIntervenant();
    }

    @Test
    void profilDansUneAutreOrganisationEstRefuse() {
        designer();
        affecter(Profil.INTERVENANT, organisation("Autre", null));
        refuseIntervenant();
    }

    @Test
    void compteDesactiveEstRefuse() {
        designer();
        affecter(Profil.INTERVENANT, dgsi);
        awa.setActif(false);
        refuseIntervenant();
    }

    @Test
    void sansOrganisationLaDesignationSuffit() {
        procedure.setOrganisation(null);
        designer();
        assertDoesNotThrow(() -> service.exigerIntervenant(dossier, verification, awaId));
    }

    @Test
    void responsableAvecProfilEstAccepte() {
        procedure.setResponsable(awa);
        affecter(Profil.RESPONSABLE_PROCEDURE, dgsi);
        assertDoesNotThrow(() -> service.exigerResponsable(dossier, awaId));
    }

    @Test
    void intervenantNePeutPasAgirCommeResponsable() {
        Utilisateur autre = new Utilisateur();
        autre.setId(UUID.randomUUID());
        procedure.setResponsable(autre);
        designer();
        affecter(Profil.INTERVENANT, dgsi);
        assertThrows(HabilitationException.class, () -> service.exigerResponsable(dossier, awaId));
    }

    @Test
    void sansResponsableDesigneToutLeMondeEstRefuse() {
        assertThrows(HabilitationException.class, () -> service.exigerResponsable(dossier, awaId));
    }

    @Test
    void ecritureReserveeAuxPersonnesConcernees() {
        assertDoesNotThrow(() -> service.exigerEcriture(dossier, "citoyen"));
        assertThrows(HabilitationException.class, () -> service.exigerEcriture(dossier, awaId));
        designer();
        affecter(Profil.INTERVENANT, dgsi);
        assertDoesNotThrow(() -> service.exigerEcriture(dossier, awaId));
    }

    @Test
    void lUsagerCorrigeAvantLeDepotOuPendantUnComplement() {
        for (StatutDossier statut : StatutDossier.values()) {
            dossier.setStatut(statut);
            if (statut == StatutDossier.BROUILLON || statut == StatutDossier.EN_ATTENTE_COMPLEMENT) {
                assertDoesNotThrow(() -> service.exigerCorrectionOuverte(dossier, "citoyen"));
            } else {
                assertThrows(HabilitationException.class, () -> service.exigerCorrectionOuverte(dossier, "citoyen"));
            }
            // La règle ne concerne que l'usager : l'agent est contrôlé par exigerEcriture.
            assertDoesNotThrow(() -> service.exigerCorrectionOuverte(dossier, awaId));
        }
    }

    @Test
    void lUsagerNeRemplitPasLesChampsDesAgents() {
        verification.setTypeOperation("VALIDATION");
        assertThrows(HabilitationException.class,
                () -> service.exigerChampsUsager(dossier, verification, "citoyen"));
        assertDoesNotThrow(() -> service.exigerChampsUsager(dossier, verification, awaId));
        Operation saisie = new Operation();
        saisie.setTypeOperation("SAISIE");
        assertDoesNotThrow(() -> service.exigerChampsUsager(dossier, saisie, "citoyen"));
    }

    @Test
    void leProfilVautPourLOrganisationEtSesFilles() {
        assertFalse(service.possedeProfil(awa.getId(), dgsi, Profil.INTERVENANT));
        affecter(Profil.INTERVENANT, ministere);
        assertTrue(service.possedeProfil(awa.getId(), dgsi, Profil.INTERVENANT));
        assertFalse(service.possedeProfil(awa.getId(), dgsi, Profil.RESPONSABLE_PROCEDURE));
    }

    @Test
    void unAgentNeLitQueLesDossiersDeSesOperations() {
        dossier.setStatut(StatutDossier.SOUMIS);
        dossier.getProcedureVersion().setId(UUID.randomUUID());
        affecter(Profil.INTERVENANT, dgsi);
        assertFalse(service.peutLire(dossier, awaId));
        lenient().when(intervenants.existsByOperationProcedureVersionIdAndUtilisateurId(
                dossier.getProcedureVersion().getId(), awa.getId())).thenReturn(true);
        assertTrue(service.peutLire(dossier, awaId));
        dossier.setStatut(StatutDossier.BROUILLON);
        assertFalse(service.peutLire(dossier, awaId));
    }
}
