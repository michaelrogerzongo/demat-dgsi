package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.TableauDeBordDto;
import bf.gov.dgsi.demat.service.TableauDeBordService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Chiffres du tableau de bord : chacun ne reçoit que ceux de son périmètre. */
@RestController
@RequestMapping("/tableau-de-bord")
@PreAuthorize("hasAnyRole('AGENT','ADMIN','SUPER_ADMIN')")
public class TableauDeBordController {

    private final TableauDeBordService service;

    public TableauDeBordController(TableauDeBordService service) {
        this.service = service;
    }

    @GetMapping
    public TableauDeBordDto lire(Authentication authentication) {
        return service.lire(authentication.getName());
    }
}
