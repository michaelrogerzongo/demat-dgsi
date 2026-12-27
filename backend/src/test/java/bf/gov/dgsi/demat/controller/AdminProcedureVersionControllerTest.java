package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.procedure.StatutVersion;
import bf.gov.dgsi.demat.dto.ProcedureVersionAdminDto;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.ProcedureVersionAdminService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminProcedureVersionControllerTest {

    @Mock
    private ProcedureVersionAdminService service;

    private AdminProcedureVersionController controller;

    @BeforeEach
    void preparer() {
        controller = new AdminProcedureVersionController(service);
    }

    private static JwtAuthenticationToken jeton() {
        Jwt jwt = Jwt.withTokenValue("jeton-de-test")
                .header("alg", "none")
                .subject("kc-1")
                .claim("preferred_username", "admin")
                .build();
        return new JwtAuthenticationToken(jwt);
    }

    private static ProcedureVersionAdminDto.Vue vue(int numero, StatutVersion statut) {
        return new ProcedureVersionAdminDto.Vue(UUID.randomUUID(), "CASIER_JUD", numero,
                "Règle", null, LocalDate.of(2027, 1, 1), null, statut, false, 3, null, null);
    }

    @Test
    void creerRepond201EtPrendLAuteurDansLeJeton() {
        ProcedureVersionAdminDto.Creation demande = new ProcedureVersionAdminDto.Creation(
                "Règle", null, LocalDate.of(2027, 1, 1), null);
        ProcedureVersionAdminDto.Vue creee = vue(2, StatutVersion.BROUILLON);
        when(service.creer(eq("CASIER_JUD"), eq(demande), any(AuteurInfo.class))).thenReturn(creee);
        MockHttpServletRequest http = new MockHttpServletRequest();
        http.setRemoteAddr("10.0.0.5");

        ResponseEntity<ProcedureVersionAdminDto.Vue> reponse =
                controller.creer("CASIER_JUD", demande, jeton(), http);

        assertEquals(201, reponse.getStatusCode().value());
        assertSame(creee, reponse.getBody());
        ArgumentCaptor<AuteurInfo> auteur = ArgumentCaptor.forClass(AuteurInfo.class);
        verify(service).creer(eq("CASIER_JUD"), eq(demande), auteur.capture());
        assertEquals("kc-1", auteur.getValue().id());
        assertEquals("admin", auteur.getValue().nom());
        assertEquals("ADMIN", auteur.getValue().type());
        assertEquals("10.0.0.5", auteur.getValue().ipAdresse());
    }

    @Test
    void activerTransmetLeNumeroEtLActivation() {
        ProcedureVersionAdminDto.Vue active = vue(2, StatutVersion.EN_VIGUEUR);
        when(service.changerActivation(eq("CASIER_JUD"), eq(2), eq(true), any(AuteurInfo.class)))
                .thenReturn(active);

        ProcedureVersionAdminDto.Vue reponse =
                controller.activer("CASIER_JUD", 2, jeton(), new MockHttpServletRequest());

        assertSame(active, reponse);
    }
}
