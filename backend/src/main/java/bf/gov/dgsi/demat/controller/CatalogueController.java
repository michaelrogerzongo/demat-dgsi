package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.ProcedureDto;
import bf.gov.dgsi.demat.dto.ProcedureVersionDto;
import bf.gov.dgsi.demat.dto.OperationDto;
import bf.gov.dgsi.demat.dto.ChampDto;
import bf.gov.dgsi.demat.mapper.CatalogueMapper;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.StatutProcedure;
import bf.gov.dgsi.demat.service.CatalogueService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/catalogue")
public class CatalogueController {

    @Autowired
    private CatalogueService catalogueService;

    @Autowired
    private CatalogueMapper catalogueMapper;

    /** Catalogue public : seules les procédures actives sont visibles. */
    @GetMapping("/procedures")
    public ResponseEntity<List<ProcedureDto>> listerProcedures() {
        List<Procedure> actives = catalogueService.findAllProcedures().stream()
                .filter(CatalogueController::publique)
                .collect(Collectors.toList());
        return ResponseEntity.ok(catalogueMapper.toProcedureDtoList(actives));
    }

    /** Une procédure désactivée n'existe plus pour le public. */
    @GetMapping("/procedures/{code}")
    public ResponseEntity<ProcedureDto> getProcedure(@PathVariable String code) {
        return catalogueService.getProcedureOptional(code)
                .filter(CatalogueController::publique)
                .map(catalogueMapper::toDto)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/procedures/{code}/versions")
    public ResponseEntity<List<ProcedureVersionDto>> listerVersions(@PathVariable String code) {
        List<ProcedureVersionDto> versions = catalogueMapper.toProcedureVersionDtoList(catalogueService.findVersionsByProcedure(code));
        return ResponseEntity.ok(versions);
    }

    @GetMapping("/procedures/{code}/versions/{versionNumero}/operations")
    public ResponseEntity<List<OperationDto>> listerOperations(
            @PathVariable String code,
            @PathVariable Integer versionNumero) {
        List<OperationDto> operations = catalogueMapper.toOperationDtoList(catalogueService.findOperationsByVersion(versionNumero, code));
        return ResponseEntity.ok(operations);
    }

    @GetMapping("/procedures/{code}/versions/{versionNumero}/champs")
    public ResponseEntity<List<ChampDto>> listerChamps(
            @PathVariable String code,
            @PathVariable Integer versionNumero) {
        List<ChampDto> champs = catalogueMapper.toChampDtoList(catalogueService.findChampsByOperation(versionNumero, code));
        return ResponseEntity.ok(champs);
    }

    /** Un brouillon ou une procédure archivée n'apparaît pas au public. */
    private static boolean publique(Procedure p) {
        return Boolean.TRUE.equals(p.getActive()) && p.getStatut() == StatutProcedure.PUBLIEE;
    }
}
