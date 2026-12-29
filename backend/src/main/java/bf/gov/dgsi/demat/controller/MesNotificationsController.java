package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.MaNotificationDto;
import bf.gov.dgsi.demat.dto.PageDto;
import bf.gov.dgsi.demat.security.ContexteUtilisateurService;
import bf.gov.dgsi.demat.service.MesNotificationsService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/mes-notifications")
@PreAuthorize("isAuthenticated()")
public class MesNotificationsController {

    private final MesNotificationsService service;
    private final ContexteUtilisateurService securite;

    public MesNotificationsController(MesNotificationsService service, ContexteUtilisateurService securite) {
        this.service = service;
        this.securite = securite;
    }

    @GetMapping
    public PageDto<MaNotificationDto> lister(@RequestParam(defaultValue = "false") boolean nonLues,
                                             @RequestParam(defaultValue = "1") int page,
                                             @RequestParam(defaultValue = "10") int taille,
                                             Authentication authentication) {
        return service.lister(moi(authentication), nonLues, page, taille);
    }

    @GetMapping("/non-lues")
    public Map<String, Long> compterNonLues(Authentication authentication) {
        return Map.of("nombre", service.compterNonLues(moi(authentication)));
    }

    @PutMapping("/{id}/lue")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void marquerLue(@PathVariable UUID id, Authentication authentication) {
        service.marquerLue(id, moi(authentication));
    }

    @PutMapping("/lues")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void toutMarquerLu(Authentication authentication) {
        service.toutMarquerLu(moi(authentication));
    }

    private String moi(Authentication authentication) {
        return securite.extraire(authentication).id();
    }
}
