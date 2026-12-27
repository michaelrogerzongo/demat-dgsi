package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.DossierDto;
import bf.gov.dgsi.demat.dto.ReponseComplementDto;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.mapper.DossierMapper;
import bf.gov.dgsi.demat.service.ReponseComplementService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/public/dossiers")
public class ReponseComplementController {

    private final ReponseComplementService service;
    private final DossierMapper mapper;

    public ReponseComplementController(ReponseComplementService service, DossierMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping("/{reference}/repondre-complement")
    public ResponseEntity<DossierDto> repondre(@PathVariable String reference,
                                                @Valid @RequestBody ReponseComplementDto dto) {
        Dossier dossier = service.repondre(reference, dto.getCodeSuivi(), dto.getCommentaire());
        DossierDto sortie = mapper.toDto(dossier);
        sortie.setRevision(dossier.getRevision());
        return ResponseEntity.ok(sortie);
    }
}
