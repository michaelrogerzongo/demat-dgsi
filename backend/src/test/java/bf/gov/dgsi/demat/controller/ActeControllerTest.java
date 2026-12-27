package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.security.ContexteUtilisateurService;
import bf.gov.dgsi.demat.acte.ActeDelivre;
import bf.gov.dgsi.demat.acte.StatutActe;
import bf.gov.dgsi.demat.acte.repo.ActeDelivreRepository;
import bf.gov.dgsi.demat.dto.ActeCreationDto;
import bf.gov.dgsi.demat.dto.ActeDelivreDto;
import bf.gov.dgsi.demat.dto.MotifRevocationDto;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.mapper.ActeMapper;
import bf.gov.dgsi.demat.service.ActeDelivreService;
import bf.gov.dgsi.demat.service.ActePdfService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActeControllerTest {

    @Mock private ActePdfService pdfService;
    @Mock private ActeDelivreRepository acteRepository;
    @Mock private ActeMapper mapper;
    @Mock private ActeDelivreService acteService;
    @Mock private Authentication authentication;
    @Mock private HttpServletRequest http;

    private ActeController controller;

    @Mock private ContexteUtilisateurService securite;

    @BeforeEach
    void setUp() {
        controller = new ActeController(pdfService, acteRepository, mapper, acteService, securite);
        Jwt jwt = Jwt.withTokenValue("fake")
                .header("alg", "none")
                .claim("sub", "agent-sub-1")
                .claim("preferred_username", "agent")
                .claim("realm_access", Map.of("roles", List.of("ROLE_AGENT")))
                .build();
        lenient().when(authentication.getName()).thenReturn("agent-sub-1");
        lenient().when(authentication.getPrincipal()).thenReturn(jwt);
        lenient().when(http.getRemoteAddr()).thenReturn("127.0.0.1");
        lenient().when(http.getHeader("User-Agent")).thenReturn("junit");
    }

    private ActeDelivre acteValide(UUID dossierId) {
        ActeDelivre a = new ActeDelivre();
        a.setId(UUID.randomUUID());
        a.setReference("ACT-2026-ABCDEF123456");
        a.setTypeActe("EXTRAIT_CASIER_JUDICIAIRE");
        a.setLibelle("Extrait de casier judiciaire");
        a.setStatut(StatutActe.VALIDE);
        a.setDateDelivrance(Instant.now());
        return a;
    }

    @Test
    void creerActeAgentRenvoie201EtGenereReference() {
        UUID dossierId = UUID.randomUUID();
        ActeCreationDto dto = new ActeCreationDto();
        dto.setDossierId(dossierId);

        ActeDelivre cree = acteValide(dossierId);
        when(acteService.delivrer(eq(dossierId), eq(null), any(AuteurInfo.class))).thenReturn(cree);
        ActeDelivreDto vue = new ActeDelivreDto();
        vue.setId(cree.getId());
        vue.setReference(cree.getReference());
        vue.setStatut(StatutActe.VALIDE);
        when(mapper.toDto(cree)).thenReturn(vue);

        ResponseEntity<ActeDelivreDto> r = controller.creerActe(dto, authentication, http);

        assertEquals(HttpStatus.CREATED, r.getStatusCode());
        assertNotNull(r.getBody());
        assertEquals("ACT-2026-ABCDEF123456", r.getBody().getReference());
        assertEquals(StatutActe.VALIDE, r.getBody().getStatut());

        ArgumentCaptor<AuteurInfo> captor = ArgumentCaptor.forClass(AuteurInfo.class);
        verify(acteService).delivrer(eq(dossierId), eq(null), captor.capture());
        assertEquals("AGENT", captor.getValue().type());
    }

    @Test
    void getParReferenceRetourne200SiTrouve() {
        ActeDelivre a = acteValide(UUID.randomUUID());
        when(acteRepository.findByReference("ACT-2026-ABCDEF123456")).thenReturn(a);
        ActeDelivreDto vue = new ActeDelivreDto();
        vue.setReference(a.getReference());
        when(mapper.toDto(a)).thenReturn(vue);

        ResponseEntity<ActeDelivreDto> r = controller.getParReference("ACT-2026-ABCDEF123456", authentication);

        assertEquals(HttpStatus.OK, r.getStatusCode());
        assertNotNull(r.getBody());
        assertEquals("ACT-2026-ABCDEF123456", r.getBody().getReference());
    }

    @Test
    void getParReferenceLeve404SiAbsent() {
        when(acteRepository.findByReference("ACT-INCONNU")).thenReturn(null);
        assertThrows(RessourceIntrouvableException.class,
                () -> controller.getParReference("ACT-INCONNU", authentication));
    }

    @Test
    void pdfRenvoieBytesAvecContentTypeApplicationPdf() {
        byte[] contenu = "%PDF-1.4 fake".getBytes();
        when(pdfService.genererPdf("ACT-2026-ABCDEF123456")).thenReturn(contenu);

        ResponseEntity<byte[]> r = controller.pdf("ACT-2026-ABCDEF123456", authentication);

        assertEquals(HttpStatus.OK, r.getStatusCode());
        assertEquals(org.springframework.http.MediaType.APPLICATION_PDF, r.getHeaders().getContentType());
        assertArrayEquals(contenu, r.getBody());
    }

    @Test
    void listerParDossierRenvoieLaListeMappee() {
        UUID dossierId = UUID.randomUUID();
        ActeDelivre a = acteValide(dossierId);
        when(acteRepository.findByDossierId(dossierId)).thenReturn(List.of(a));
        ActeDelivreDto vue = new ActeDelivreDto();
        vue.setReference(a.getReference());
        when(mapper.toDtoList(List.of(a))).thenReturn(List.of(vue));

        ResponseEntity<List<ActeDelivreDto>> r = controller.listerParDossier(dossierId, authentication);

        assertEquals(HttpStatus.OK, r.getStatusCode());
        assertEquals(1, r.getBody().size());
        assertEquals("ACT-2026-ABCDEF123456", r.getBody().get(0).getReference());
    }

    @Test
    void annulerActeAppelleLeServiceEtRenvoieLActeAnnule() {
        UUID acteId = UUID.randomUUID();
        MotifRevocationDto dto = new MotifRevocationDto();
        dto.setMotif("Erreur sur le bulletin delivre");

        ActeDelivre annule = acteValide(UUID.randomUUID());
        annule.setStatut(StatutActe.ANNULE);
        annule.setMotifRevocation(dto.getMotif());
        when(acteService.annuler(eq(acteId), eq(dto.getMotif()), any(AuteurInfo.class)))
                .thenReturn(annule);
        ActeDelivreDto vue = new ActeDelivreDto();
        vue.setStatut(StatutActe.ANNULE);
        vue.setMotifRevocation(dto.getMotif());
        when(mapper.toDto(annule)).thenReturn(vue);

        ResponseEntity<ActeDelivreDto> r = controller.annulerActe(acteId, dto, authentication, http);

        assertEquals(HttpStatus.OK, r.getStatusCode());
        assertEquals(StatutActe.ANNULE, r.getBody().getStatut());
        assertEquals(dto.getMotif(), r.getBody().getMotifRevocation());

        ArgumentCaptor<AuteurInfo> captor = ArgumentCaptor.forClass(AuteurInfo.class);
        verify(acteService).annuler(eq(acteId), eq(dto.getMotif()), captor.capture());
        assertEquals("AGENT", captor.getValue().type());
    }

    @Test
    void lireLActeDUnAutreUsagerEstRefuse() {
        ActeDelivre a = acteValide(UUID.randomUUID());
        when(acteRepository.findByReference(a.getReference())).thenReturn(a);
        org.mockito.Mockito.doThrow(new org.springframework.security.access.AccessDeniedException("non"))
                .when(securite).exigerAccesDossier(any(), any());
        org.mockito.Mockito.doThrow(new org.springframework.security.access.AccessDeniedException("non"))
                .when(securite).exigerTelechargement(any(), any());

        org.junit.jupiter.api.Assertions.assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> controller.getParReference(a.getReference(), authentication));
        org.junit.jupiter.api.Assertions.assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> controller.pdf(a.getReference(), authentication));
    }
}
