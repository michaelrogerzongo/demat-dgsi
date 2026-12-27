package bf.gov.dgsi.demat.utilisateur;

import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.service.AuditService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.utilisateur.repo.AffectationRepository;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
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
class UtilisateurServiceTest {

    @Mock private UtilisateurRepository repository;
    @Mock private AffectationRepository affectationRepository;
    @Mock private AuditService auditService;

    private UtilisateurService service;
    private final AuteurInfo admin = new AuteurInfo("kc-admin", "admin", "AGENT", null, null);
    private final UUID id = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new UtilisateurService(repository, affectationRepository, auditService);
        lenient().when(repository.save(any(Utilisateur.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(affectationRepository.findByUtilisateurId(any())).thenReturn(List.of());
    }

    private Jwt jwtAgent(UUID sub) {
        return Jwt.withTokenValue("t")
                .header("alg", "none")
                .subject(sub.toString())
                .claim("preferred_username", "agent")
                .claim("given_name", "Awa")
                .claim("family_name", "Traoré")
                .claim("email", "awa@test.bf")
                .claim("realm_access", java.util.Map.of("roles", List.of("ROLE_AGENT")))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
    }

    private Jwt jwtCitoyen(UUID sub) {
        return Jwt.withTokenValue("t")
                .header("alg", "none")
                .subject(sub.toString())
                .claim("preferred_username", "citoyen")
                .claim("email", "citoyen@test.bf")
                .claim("realm_access", java.util.Map.of("roles", List.of("ROLE_CITOYEN")))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
    }

    private Utilisateur user(String nom, Utilisateur.TypeUtilisateur type) {
        Utilisateur u = new Utilisateur();
        u.setId(id);
        u.setNom(nom);
        u.setTypeUtilisateur(type);
        u.setActif(true);
        return u;
    }

    @Test
    void synchroniserCreeUnAgentAuPremierLogin() {
        Jwt jwt = jwtAgent(id);
        when(repository.findById(id)).thenReturn(Optional.empty());

        Utilisateur u = service.synchroniserDepuisJeton(jwt);
        assertEquals(id, u.getId());
        assertEquals(Utilisateur.TypeUtilisateur.AGENT, u.getTypeUtilisateur());
        assertEquals("Awa Traoré", u.getNom());
        verify(auditService).enregistrerSucces(eq("UTILISATEUR"), any(), eq("SYNCHRONISATION_KEYCLOAK"),
                any(), any(), any());
    }

    @Test
    void synchroniserCreeUnCitoyenAuPremierLogin() {
        Jwt jwt = jwtCitoyen(id);
        when(repository.findById(id)).thenReturn(Optional.empty());

        Utilisateur u = service.synchroniserDepuisJeton(jwt);
        assertEquals(Utilisateur.TypeUtilisateur.CITOYEN, u.getTypeUtilisateur());
    }

    @Test
    void synchroniserMetAJourLeNomSiChange() {
        Jwt jwt = jwtAgent(id);
        Utilisateur existant = user("Ancien Nom", Utilisateur.TypeUtilisateur.AGENT);
        when(repository.findById(id)).thenReturn(Optional.of(existant));

        Utilisateur u = service.synchroniserDepuisJeton(jwt);
        assertEquals("Awa Traoré", u.getNom());
    }

    @Test
    void synchroniserIdempotentSiRienNaChange() {
        Jwt jwt = jwtAgent(id);
        Utilisateur existant = user("Awa Traoré", Utilisateur.TypeUtilisateur.AGENT);
        existant.setEmail("awa@test.bf");
        when(repository.findById(id)).thenReturn(Optional.of(existant));

        service.synchroniserDepuisJeton(jwt);
        verify(repository, never()).save(any());
    }

    @Test
    void modifierChangeLeNom() {
        Utilisateur u = user("Ancien", Utilisateur.TypeUtilisateur.AGENT);
        when(repository.findById(id)).thenReturn(Optional.of(u));

        var vue = service.modifier(id, new UtilisateurDto.Modification("Nouveau", null, null, null), admin);
        assertEquals("Nouveau", vue.nom());
    }

    @Test
    void modifierRefuseEmailDejaUtilise() {
        UUID autre = UUID.randomUUID();
        Utilisateur existant = user("A", Utilisateur.TypeUtilisateur.AGENT);
        Utilisateur concurrent = new Utilisateur();
        concurrent.setId(autre);
        when(repository.findById(id)).thenReturn(Optional.of(existant));
        when(repository.findByEmail("dup@test.bf")).thenReturn(Optional.of(concurrent));

        assertThrows(ConflitException.class,
                () -> service.modifier(id, new UtilisateurDto.Modification("A", "dup@test.bf", null, null), admin));
    }

    @Test
    void modifierInconnuEchoue() {
        when(repository.findById(id)).thenReturn(Optional.empty());
        assertThrows(RessourceIntrouvableException.class,
                () -> service.modifier(id, new UtilisateurDto.Modification("X", null, null, null), admin));
    }

    @Test
    void changerActivationIdempotent() {
        Utilisateur u = user("A", Utilisateur.TypeUtilisateur.AGENT);
        when(repository.findById(id)).thenReturn(Optional.of(u));
        service.changerActivation(id, true, admin);
        verify(repository, never()).save(any());
    }

    @Test
    void desactiverPuisReactiver() {
        Utilisateur u = user("A", Utilisateur.TypeUtilisateur.AGENT);
        when(repository.findById(id)).thenReturn(Optional.of(u));
        assertFalse(service.changerActivation(id, false, admin).actif());
        assertTrue(service.changerActivation(id, true, admin).actif());
    }

    @Test
    void listerParTypeAgent() {
        when(repository.findByTypeUtilisateur(Utilisateur.TypeUtilisateur.AGENT))
                .thenReturn(List.of(user("A", Utilisateur.TypeUtilisateur.AGENT)));
        assertEquals(1, service.lister(Utilisateur.TypeUtilisateur.AGENT).size());
    }

    @Test
    void consulterInconnuEchoue() {
        when(repository.findById(id)).thenReturn(Optional.empty());
        assertThrows(RessourceIntrouvableException.class, () -> service.consulter(id));
    }

    @Test
    void unCitoyenDevenuAgentDansKeycloakLeDevientEnBase() {
        when(repository.findById(id)).thenReturn(
                Optional.of(user("Awa Traoré", Utilisateur.TypeUtilisateur.CITOYEN)));
        assertEquals(Utilisateur.TypeUtilisateur.AGENT,
                service.synchroniserDepuisJeton(jwtAgent(id)).getTypeUtilisateur());
    }
}
