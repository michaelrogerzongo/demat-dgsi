package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.security.ContexteUtilisateurService;
import bf.gov.dgsi.demat.security.HabilitationService;
import bf.gov.dgsi.demat.service.DossierService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Droits de l'utilisateur connecté sur un dossier. L'écran s'en sert pour n'afficher que les actions possibles. */
@RestController
@RequestMapping("/dossiers")
public class HabilitationController {

    private final DossierService dossierService;
    private final ContexteUtilisateurService securite;
    private final HabilitationService habilitation;

    public HabilitationController(DossierService dossierService,
                                  ContexteUtilisateurService securite,
                                  HabilitationService habilitation) {
        this.dossierService = dossierService;
        this.securite = securite;
        this.habilitation = habilitation;
    }

    @GetMapping("/{reference}/habilitations")
    public HabilitationService.Droits lire(@PathVariable String reference, Authentication authentication) {
        Dossier dossier = dossierService.findByReference(reference);
        if (dossier == null) {
            throw new RessourceIntrouvableException("Dossier introuvable : " + reference);
        }
        var ctx = securite.extraire(authentication);
        securite.exigerAccesDossier(dossier, ctx);
        return habilitation.droits(dossier, ctx.id());
    }
}
