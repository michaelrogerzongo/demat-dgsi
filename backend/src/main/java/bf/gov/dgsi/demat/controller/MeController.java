package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.utilisateur.UtilisateurDto;
import bf.gov.dgsi.demat.utilisateur.UtilisateurService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints "moi" pour l'utilisateur connecté.
 * Le premier appel à /moi/synchroniser crée l'utilisateur en base
 * à partir du jeton Keycloak (sub = id, rôles = type).
 */
@RestController
@RequestMapping("/moi")
public class MeController {

    private final UtilisateurService utilisateurService;

    public MeController(UtilisateurService utilisateurService) {
        this.utilisateurService = utilisateurService;
    }

    @PostMapping("/synchroniser")
    public UtilisateurDto.Vue synchroniser(@AuthenticationPrincipal Jwt jwt) {
        var u = utilisateurService.synchroniserDepuisJeton(jwt);
        return utilisateurService.consulter(u.getId());
    }

    @GetMapping
    public UtilisateurDto.Vue moi(@AuthenticationPrincipal Jwt jwt) {
        var u = utilisateurService.synchroniserDepuisJeton(jwt);
        return utilisateurService.consulter(u.getId());
    }
}
