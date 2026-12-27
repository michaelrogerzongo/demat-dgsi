package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.utilisateur.AffectationService;
import bf.gov.dgsi.demat.dto.ProcedureOrganisationAdminDto.*;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.organisation.repo.OrganisationRepository;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ProcedureOrganisationServiceTest {

    @Mock private ProcedureRepository procedureRepository;
    @Mock private OrganisationRepository organisationRepository;
    @Mock private UtilisateurRepository utilisateurRepository;
    @Mock private AuditService auditService;

    private ProcedureOrganisationService service;

    private final AuteurInfo admin = new AuteurInfo("kc-1", "admin", "ADMIN", null, null);
    private Procedure procedure;

    @Mock private AffectationService affectations;

    @BeforeEach
    void setUp() {
        service = new ProcedureOrganisationService(procedureRepository, organisationRepository,
                utilisateurRepository, auditService, affectations);
        procedure = new Procedure();
        procedure.setId(UUID.randomUUID());
        procedure.setCode("CASIER_JUD");
        procedure.setLibelle("Casier judiciaire");
        lenient().when(procedureRepository.findByCode("CASIER_JUD")).thenReturn(procedure);
        lenient().when(procedureRepository.save(any(Procedure.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void consulterRetourneNullSiNonAssignes() {
        Vue v = service.consulter("CASIER_JUD");
        assertNull(v.organisationId());
        assertNull(v.responsableId());
    }

    @Test
    void remplacerAssigneOrganisationEtResponsableEtAudite() {
        Organisation org = new Organisation();
        org.setId(UUID.randomUUID());
        org.setNom("Direction du Casier judiciaire");
        Utilisateur resp = new Utilisateur();
        resp.setId(UUID.randomUUID());
        resp.setNom("Awa Traoré");

        lenient().when(organisationRepository.findById(org.getId())).thenReturn(Optional.of(org));
        lenient().when(utilisateurRepository.findById(resp.getId())).thenReturn(Optional.of(resp));

        Vue v = service.remplacer("CASIER_JUD",
                new Remplacement(org.getId(), resp.getId()), admin);

        assertEquals("Direction du Casier judiciaire", v.organisationNom());
        assertEquals("Awa Traoré", v.responsableNom());
        verify(auditService).enregistrerSucces(eq("PROCEDURE"), eq(procedure.getId()),
                eq("ORGANISATION_RESPONSABLE"), any(), any(), eq(admin));
    }

    @Test
    void remplacerAvecOrganisationInconnueEchoue() {
        UUID inconnu = UUID.randomUUID();
        lenient().when(organisationRepository.findById(inconnu)).thenReturn(Optional.empty());

        assertThrows(RessourceIntrouvableException.class,
                () -> service.remplacer("CASIER_JUD",
                        new Remplacement(inconnu, null), admin));
    }

    @Test
    void remplacerAvecResponsableInconnuEchoue() {
        UUID inconnu = UUID.randomUUID();
        lenient().when(utilisateurRepository.findById(inconnu)).thenReturn(Optional.empty());

        assertThrows(RessourceIntrouvableException.class,
                () -> service.remplacer("CASIER_JUD",
                        new Remplacement(null, inconnu), admin));
    }

    @Test
    void remplacerAvecDeuxNullDesassigne() {
        Vue v = service.remplacer("CASIER_JUD", new Remplacement(null, null), admin);
        assertNull(v.organisationId());
        assertNull(v.responsableId());
    }

    @Test
    void changerDeManagerDonneLeProfilAuNouveauEtLAncienGardeLeSien() {
        Organisation org = new Organisation();
        org.setId(UUID.randomUUID());
        org.setNom("DGSI");
        Utilisateur ancien = new Utilisateur();
        ancien.setId(UUID.randomUUID());
        ancien.setNom("Ancien");
        Utilisateur nouveau = new Utilisateur();
        nouveau.setId(UUID.randomUUID());
        nouveau.setNom("Nouveau");
        procedure.setOrganisation(org);
        procedure.setResponsable(ancien);
        lenient().when(organisationRepository.findById(org.getId())).thenReturn(Optional.of(org));
        lenient().when(utilisateurRepository.findById(nouveau.getId())).thenReturn(Optional.of(nouveau));

        service.remplacer("CASIER_JUD", new Remplacement(org.getId(), nouveau.getId()), admin);

        verify(affectations).donnerSiAbsent(nouveau, org, "RESPONSABLE_PROCEDURE", admin);
        verify(affectations, never()).retirer(any(), any(), any(), any());
    }
}
