package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.LigneFileAttenteDto;
import bf.gov.dgsi.demat.service.FileAttenteService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * File d'attente d'un agent (cas complet 2.1).
 * L'agent voit les lignes de ses opérations en attente, tant que personne
 * d'autre ne les a prises en charge.
 */
@RestController
@RequestMapping("/agent/file-attente")
@PreAuthorize("hasAnyRole('AGENT','ADMIN','SUPER_ADMIN')")
public class FileAttenteController {

    private final FileAttenteService service;

    public FileAttenteController(FileAttenteService service) {
        this.service = service;
    }

    @GetMapping
    public List<LigneFileAttenteDto> lister(Authentication authentication) {
        return service.listerEnAttente(authentication.getName());
    }
}
