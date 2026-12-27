package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.security.HabilitationService;
import bf.gov.dgsi.demat.dossier.ChampValeur;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.repo.ChampValeurRepository;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.dto.ChampValeurDto;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.mapper.ChampValeurMapper;
import bf.gov.dgsi.demat.procedure.Champ;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.repo.ChampRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationRepository;
import bf.gov.dgsi.demat.security.ContexteUtilisateurService;
import bf.gov.dgsi.demat.service.ChampValeurService;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChampValeurControllerTest {

    @Mock private ChampValeurService service;
    @Mock private ChampValeurRepository champValeurRepository;
    @Mock private DossierRepository dossierRepository;
    @Mock private ChampRepository champRepository;
    @Mock private OperationRepository operationRepository;
    @Mock private ChampValeurMapper mapper;
    @Mock private ContexteUtilisateurService securite;
    @Mock private Authentication authentication;
    @Mock private HttpServletRequest httpRequest;
    @Mock private Jwt jwt;

    private ChampValeurController controller;
    private final UUID dossierId = UUID.randomUUID();
    private final UUID champId = UUID.randomUUID();
    private final UUID operationId = UUID.randomUUID();
    private final UUID valeurId = UUID.randomUUID();

    @Mock private HabilitationService habilitation;

    @BeforeEach
    void setUp() {
        controller = new ChampValeurController(service, champValeurRepository, dossierRepository,
                champRepository, operationRepository, mapper, securite, habilitation);
        lenient().when(securite.extraire(any())).thenReturn(
                new ContexteUtilisateurService.Contexte("user1", "fatimata", false, true, false, false));
        lenient().when(authentication.getName()).thenReturn("user1");
        lenient().when(authentication.getPrincipal()).thenReturn(jwt);
        lenient().when(jwt.getClaimAsString("preferred_username")).thenReturn("fatimata");
    }

    private Dossier dossier() {
        Dossier d = new Dossier();
        d.setId(dossierId);
        return d;
    }

    private Champ champ(Champ.TypeChamp type) {
        Champ c = new Champ();
        c.setId(champId);
        c.setTypeChamp(type);
        return c;
    }

    private Operation operation() {
        Operation o = new Operation();
        o.setId(operationId);
        return o;
    }

    @Test
    void creerValeurTexte() {
        when(dossierRepository.findById(dossierId)).thenReturn(Optional.of(dossier()));
        when(champRepository.findById(champId)).thenReturn(Optional.of(champ(Champ.TypeChamp.TEXTE)));
        ChampValeur saved = new ChampValeur();
        when(service.sauvegarderValeur(any(), any(), eq("Fatimata"), eq("fatimata"))).thenReturn(saved);
        ChampValeurDto dto = new ChampValeurDto();
        dto.setDossierId(dossierId);
        dto.setChampId(champId);
        dto.setOperationId(operationId);
        dto.setValeurText("Fatimata");
        ChampValeurDto expected = new ChampValeurDto();
        expected.setValeurText("Fatimata");
        when(mapper.toDto(saved)).thenReturn(expected);

        ResponseEntity<ChampValeurDto> resp = controller.creerChampValeur(dto, authentication, httpRequest);

        assertEquals(HttpStatus.CREATED, resp.getStatusCode());
        assertEquals("Fatimata", resp.getBody().getValeurText());
    }

    @Test
    void creerValeurNombre() {
        when(dossierRepository.findById(dossierId)).thenReturn(Optional.of(dossier()));
        when(champRepository.findById(champId)).thenReturn(Optional.of(champ(Champ.TypeChamp.NOMBRE)));
        when(service.sauvegarderValeur(any(), any(), eq("42.5"), any())).thenReturn(new ChampValeur());
        when(mapper.toDto(any())).thenReturn(new ChampValeurDto());
        ChampValeurDto dto = new ChampValeurDto();
        dto.setDossierId(dossierId);
        dto.setChampId(champId);
        dto.setOperationId(operationId);
        dto.setValeurNombre(new java.math.BigDecimal("42.5"));

        ResponseEntity<ChampValeurDto> resp = controller.creerChampValeur(dto, authentication, httpRequest);

        assertEquals(HttpStatus.CREATED, resp.getStatusCode());
    }

    @Test
    void creerValeurDate() {
        when(dossierRepository.findById(dossierId)).thenReturn(Optional.of(dossier()));
        when(champRepository.findById(champId)).thenReturn(Optional.of(champ(Champ.TypeChamp.DATE)));
        when(service.sauvegarderValeur(any(), any(), eq("1994-05-12"), any())).thenReturn(new ChampValeur());
        when(mapper.toDto(any())).thenReturn(new ChampValeurDto());
        ChampValeurDto dto = new ChampValeurDto();
        dto.setDossierId(dossierId);
        dto.setChampId(champId);
        dto.setOperationId(operationId);
        dto.setValeurDate(LocalDate.of(1994, 5, 12));

        ResponseEntity<ChampValeurDto> resp = controller.creerChampValeur(dto, authentication, httpRequest);

        assertEquals(HttpStatus.CREATED, resp.getStatusCode());
    }

    @Test
    void creerValeurDossierInconnu() {
        when(dossierRepository.findById(dossierId)).thenReturn(Optional.empty());
        ChampValeurDto dto = new ChampValeurDto();
        dto.setDossierId(dossierId);
        dto.setChampId(champId);
        dto.setOperationId(operationId);
        dto.setValeurText("X");

        assertThrows(RessourceIntrouvableException.class,
                () -> controller.creerChampValeur(dto, authentication, httpRequest));
    }

    @Test
    void creerValeurChampInconnu() {
        when(dossierRepository.findById(dossierId)).thenReturn(Optional.of(dossier()));
        when(champRepository.findById(champId)).thenReturn(Optional.empty());
        ChampValeurDto dto = new ChampValeurDto();
        dto.setDossierId(dossierId);
        dto.setChampId(champId);
        dto.setOperationId(operationId);
        dto.setValeurText("X");

        assertThrows(RessourceIntrouvableException.class,
                () -> controller.creerChampValeur(dto, authentication, httpRequest));
    }

    @Test
    void listerParDossier() {
        when(dossierRepository.findById(dossierId)).thenReturn(Optional.of(dossier()));
        ChampValeur cv = new ChampValeur();
        when(service.lireValeurs(any())).thenReturn(List.of(cv));
        when(mapper.toDtoList(any())).thenReturn(List.of(new ChampValeurDto()));

        ResponseEntity<List<ChampValeurDto>> resp = controller.listerParDossier(dossierId, authentication);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertEquals(1, resp.getBody().size());
    }

    @Test
    void listerParDossierEtOperation() {
        when(dossierRepository.findById(dossierId)).thenReturn(Optional.of(dossier()));
        when(operationRepository.findById(operationId)).thenReturn(Optional.of(operation()));
        when(service.lireValeursOperation(any(), any())).thenReturn(List.of(new ChampValeur()));
        when(mapper.toDtoList(any())).thenReturn(List.of(new ChampValeurDto()));

        ResponseEntity<List<ChampValeurDto>> resp = controller.listerParDossierEtOperation(dossierId, operationId, authentication);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertEquals(1, resp.getBody().size());
    }

    @Test
    void listerParOperation() {
        when(champValeurRepository.findByOperationId(operationId)).thenReturn(List.of(new ChampValeur()));
        when(mapper.toDtoList(any())).thenReturn(List.of(new ChampValeurDto()));

        ResponseEntity<List<ChampValeurDto>> resp = controller.listerParOperation(operationId);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertEquals(1, resp.getBody().size());
    }

    @Test
    void mettreAJourValeurExistante() {
        when(champValeurRepository.findById(valeurId)).thenReturn(Optional.of(new ChampValeur()));
        when(dossierRepository.findById(dossierId)).thenReturn(Optional.of(dossier()));
        when(champRepository.findById(champId)).thenReturn(Optional.of(champ(Champ.TypeChamp.TEXTE)));
        when(service.sauvegarderValeur(any(), any(), eq("Nouveau"), any())).thenReturn(new ChampValeur());
        ChampValeurDto dto = new ChampValeurDto();
        dto.setDossierId(dossierId);
        dto.setChampId(champId);
        dto.setOperationId(operationId);
        dto.setValeurText("Nouveau");
        ChampValeurDto expected = new ChampValeurDto();
        expected.setValeurText("Nouveau");
        when(mapper.toDto(any())).thenReturn(expected);

        ResponseEntity<ChampValeurDto> resp = controller.mettreAJour(valeurId, dto, authentication, httpRequest);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals("Nouveau", resp.getBody().getValeurText());
    }

    @Test
    void mettreAJourValeurInexistanteEchoue() {
        when(champValeurRepository.findById(valeurId)).thenReturn(Optional.empty());
        ChampValeurDto dto = new ChampValeurDto();
        dto.setDossierId(dossierId);
        dto.setChampId(champId);
        dto.setOperationId(operationId);
        dto.setValeurText("X");

        assertThrows(RessourceIntrouvableException.class,
                () -> controller.mettreAJour(valeurId, dto, authentication, httpRequest));
    }

    @Test
    void consulterValeurExistante() {
        when(champValeurRepository.findById(valeurId)).thenReturn(Optional.of(new ChampValeur()));
        ChampValeurDto expected = new ChampValeurDto();
        expected.setValeurText("Ilboudo");
        when(mapper.toDto(any())).thenReturn(expected);

        ResponseEntity<ChampValeurDto> resp = controller.consulter(valeurId, authentication);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertEquals("Ilboudo", resp.getBody().getValeurText());
    }

    @Test
    void consulterValeurInexistanteEchoue() {
        when(champValeurRepository.findById(valeurId)).thenReturn(Optional.empty());
        assertThrows(RessourceIntrouvableException.class,
                () -> controller.consulter(valeurId, authentication));
    }

    @Test
    void telechargerFichierVerifieLeDroitSurLeDossier() {
        ChampValeur cv = new ChampValeur();
        cv.setDossier(dossier());
        cv.setFichierDonnees(new byte[]{1});
        when(champValeurRepository.findById(valeurId)).thenReturn(Optional.of(cv));

        assertEquals(HttpStatus.OK, controller.telechargerFichier(valeurId, authentication).getStatusCode());

        org.mockito.Mockito.doThrow(new org.springframework.security.access.AccessDeniedException("refus"))
                .when(securite).exigerTelechargement(eq(cv.getDossier()), any());
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> controller.telechargerFichier(valeurId, authentication));
    }
}
