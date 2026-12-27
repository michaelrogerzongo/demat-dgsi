package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.DossierCreateDto;
import bf.gov.dgsi.demat.dto.DossierDto;
import bf.gov.dgsi.demat.dto.TransitionEtatDto;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.mapper.DossierMapper;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.repo.ProcedureVersionRepository;
import bf.gov.dgsi.demat.security.ContexteUtilisateurService;
import bf.gov.dgsi.demat.service.DossierService;
import bf.gov.dgsi.demat.service.SoumissionService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DossierControllerTest {

    @Mock private DossierService dossierService;

    @Mock private SoumissionService soumissionService;
    @Mock private bf.gov.dgsi.demat.service.ReponseComplementService reponseComplementService;
    @Mock private ProcedureVersionRepository procedureVersionRepository;
    @Mock private DossierMapper mapper;
    @Mock private ContexteUtilisateurService securite;
    @Mock private Authentication authentication;
    @Mock private HttpServletRequest httpRequest;
    @Mock private Jwt jwt;

    private DossierController controller;

    private final UUID dossierId = UUID.randomUUID();
    private final UUID versionId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        controller = new DossierController(dossierService, soumissionService, reponseComplementService, procedureVersionRepository, mapper, securite);
        lenient().when(securite.extraire(any())).thenReturn(
                new ContexteUtilisateurService.Contexte("user1", "fatimata", false, true, false, false));
        lenient().when(securite.dossiersLisibles(any(), any())).thenAnswer(i -> i.getArgument(0));
        lenient().when(authentication.getName()).thenReturn("user1");
        lenient().when(authentication.getPrincipal()).thenReturn(jwt);
        lenient().when(jwt.getClaimAsString("preferred_username")).thenReturn("fatimata");
        lenient().when(jwt.getClaimAsStringList("realm_access.roles")).thenReturn(List.of("ROLE_CITOYEN"));
        lenient().when(httpRequest.getRemoteAddr()).thenReturn("127.0.0.1");
        lenient().when(httpRequest.getHeader("User-Agent")).thenReturn("test");
    }

    @Test
    void creerDossierRetourne201AvecDTO() {
        ProcedureVersion version = new ProcedureVersion();
        version.setStatut(bf.gov.dgsi.demat.procedure.StatutVersion.EN_VIGUEUR);
        when(procedureVersionRepository.findById(versionId)).thenReturn(Optional.of(version));
        Dossier dossier = new Dossier();
        when(dossierService.creerDossier(eq(version), eq("user1"), any(), any(), any())).thenReturn(dossier);
        DossierDto dto = new DossierDto();
        dto.setReference("D-0042");
        when(mapper.toDto(dossier)).thenReturn(dto);

        DossierCreateDto demande = new DossierCreateDto();
        demande.setProcedureVersionId(versionId);
        demande.setUsagerId("user1");

        ResponseEntity<DossierDto> resp = controller.creerDossier(demande, authentication, httpRequest);

        assertEquals(HttpStatus.CREATED, resp.getStatusCode());
        assertEquals("D-0042", resp.getBody().getReference());
    }

    @Test
    void creerDossierVersionIntrouvable() {
        when(procedureVersionRepository.findById(versionId)).thenReturn(Optional.empty());
        DossierCreateDto demande = new DossierCreateDto();
        demande.setProcedureVersionId(versionId);
        demande.setUsagerId("user1");

        assertThrows(RessourceIntrouvableException.class,
                () -> controller.creerDossier(demande, authentication, httpRequest));
    }

    @Test
    void getDossierExistant() {
        Dossier dossier = new Dossier();
        when(dossierService.findByReference("D-0042")).thenReturn(dossier);
        DossierDto dto = new DossierDto();
        dto.setReference("D-0042");
        when(mapper.toDto(dossier)).thenReturn(dto);

        ResponseEntity<DossierDto> resp = controller.getDossier("D-0042", authentication);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertEquals("D-0042", resp.getBody().getReference());
    }

    @Test
    void getDossierInconnuRetourne404() {
        when(dossierService.findByReference("D-9999")).thenReturn(null);
        ResponseEntity<DossierDto> resp = controller.getDossier("D-9999", authentication);
        assertEquals(HttpStatus.NOT_FOUND, resp.getStatusCode());
    }

    @Test
    void listerDossiersParStatut() {
        Dossier d = new Dossier();
        when(dossierService.lister(null, StatutDossier.BROUILLON, null)).thenReturn(List.of(d));
        DossierDto dto = new DossierDto();
        when(mapper.toDtoList(any())).thenReturn(List.of(dto));

        ResponseEntity<List<DossierDto>> resp = controller.listerDossiers(null, "BROUILLON", null, authentication);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertEquals(1, resp.getBody().size());
    }

    @Test
    void listerDossiersStatutInvalide() {
        assertThrows(IllegalArgumentException.class,
                () -> controller.listerDossiers(null, "N_IMPORTE_QUOI", null, authentication));
    }

    @Test
    void transitionnerEtatUsager() {
        Dossier dossier = new Dossier();
        dossier.setStatut(StatutDossier.BROUILLON);
        when(dossierService.findById(dossierId)).thenReturn(dossier);
        Dossier maj = new Dossier();
        maj.setStatut(StatutDossier.SOUMIS);
        when(dossierService.transitionnerEtat(eq(dossier), eq("SOUMIS"), any(), any())).thenReturn(maj);
        DossierDto dto = new DossierDto();
        dto.setStatut(StatutDossier.SOUMIS);
        when(mapper.toDto(maj)).thenReturn(dto);

        TransitionEtatDto demande = new TransitionEtatDto();
        demande.setDossierId(dossierId);
        demande.setNouveauStatut("SOUMIS");

        ResponseEntity<DossierDto> resp = controller.transitionnerEtat(demande, authentication, httpRequest);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertEquals(StatutDossier.SOUMIS, resp.getBody().getStatut());
    }

    @Test
    void transitionnerDossierIntrouvable() {
        when(dossierService.findById(dossierId)).thenReturn(null);
        TransitionEtatDto demande = new TransitionEtatDto();
        demande.setDossierId(dossierId);
        demande.setNouveauStatut("SOUMIS");

        assertThrows(RessourceIntrouvableException.class,
                () -> controller.transitionnerEtat(demande, authentication, httpRequest));
    }

    @Test
    void unAgentNePeutPasSauterLeCircuitParTransition() {
        Dossier dossier = new Dossier();
        dossier.setStatut(StatutDossier.EN_COURS);
        when(dossierService.findById(dossierId)).thenReturn(dossier);
        for (String cible : List.of("ACCEPTE", "REFUSE", "EN_ATTENTE_COMPLEMENT", "EN_COURS")) {
            TransitionEtatDto demande = new TransitionEtatDto();
            demande.setDossierId(dossierId);
            demande.setNouveauStatut(cible);
            assertThrows(bf.gov.dgsi.demat.security.HabilitationException.class,
                    () -> controller.transitionnerEtat(demande, authentication, httpRequest));
        }
    }

    @Test
    void deposerSurUneVersionArchiveeEstRefuse() {
        ProcedureVersion version = new ProcedureVersion();
        version.setStatut(bf.gov.dgsi.demat.procedure.StatutVersion.REMPLACEE);
        when(procedureVersionRepository.findById(versionId)).thenReturn(Optional.of(version));
        DossierCreateDto demande = new DossierCreateDto();
        demande.setProcedureVersionId(versionId);
        demande.setUsagerId("user1");
        assertThrows(bf.gov.dgsi.demat.exception.ConflitException.class,
                () -> controller.creerDossier(demande, authentication, httpRequest));
    }

    @Test
    void envoyerLeComplementRouvreLOperationDeLAgent() {
        Dossier dossier = new Dossier();
        dossier.setId(UUID.randomUUID());
        dossier.setUsagerId("user1");
        dossier.setStatut(bf.gov.dgsi.demat.dossier.StatutDossier.EN_ATTENTE_COMPLEMENT);
        when(dossierService.findById(dossier.getId())).thenReturn(dossier);
        when(reponseComplementService.reprendre(eq(dossier), eq("Voici"), any())).thenReturn(dossier);
        TransitionEtatDto demande = new TransitionEtatDto();
        demande.setDossierId(dossier.getId());
        demande.setNouveauStatut("EN_COURS");
        demande.setCommentaire("Voici");

        controller.transitionnerEtat(demande, authentication, httpRequest);

        org.mockito.Mockito.verify(reponseComplementService).reprendre(eq(dossier), eq("Voici"), any());
        org.mockito.Mockito.verify(dossierService, org.mockito.Mockito.never())
                .transitionnerEtat(any(Dossier.class), any(String.class), any(), any());
    }
}
