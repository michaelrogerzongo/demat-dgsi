package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.ProcedureDto;
import bf.gov.dgsi.demat.mapper.CatalogueMapper;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.service.CatalogueService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogueControllerTest {

    @Mock
    private CatalogueService catalogueService;
    @Spy
    private CatalogueMapper catalogueMapper = new CatalogueMapper();
    @InjectMocks
    private CatalogueController controller;

    private static Procedure procedure(String code, boolean active) {
        Procedure p = new Procedure();
        p.setId(UUID.randomUUID());
        p.setCode(code);
        p.setLibelle("Procédure " + code);
        p.setActive(active);
        p.setStatut(bf.gov.dgsi.demat.procedure.StatutProcedure.PUBLIEE);
        return p;
    }

    @Test
    void laListePubliqueNeMontrePasLesProceduresDesactivees() {
        when(catalogueService.findAllProcedures())
                .thenReturn(List.of(procedure("A", true), procedure("B", false)));

        ResponseEntity<List<ProcedureDto>> reponse = controller.listerProcedures();

        assertEquals(200, reponse.getStatusCode().value());
        assertEquals(List.of("A"), reponse.getBody().stream().map(ProcedureDto::getCode).toList());
    }

    @Test
    void leDetailDUneProcedureDesactiveeEstIntrouvable() {
        when(catalogueService.getProcedureOptional("B")).thenReturn(Optional.of(procedure("B", false)));

        assertEquals(404, controller.getProcedure("B").getStatusCode().value());
    }

    @Test
    void leDetailDUneProcedureActiveEstRenvoye() {
        when(catalogueService.getProcedureOptional("A")).thenReturn(Optional.of(procedure("A", true)));

        ResponseEntity<ProcedureDto> reponse = controller.getProcedure("A");

        assertEquals(200, reponse.getStatusCode().value());
        assertEquals("A", reponse.getBody().getCode());
    }

    @Test
    void unBrouillonNEstPasPublic() {
        Procedure brouillon = procedure("C", true);
        brouillon.setStatut(bf.gov.dgsi.demat.procedure.StatutProcedure.BROUILLON);
        when(catalogueService.findAllProcedures()).thenReturn(List.of(brouillon));
        assertEquals(List.of(), controller.listerProcedures().getBody());
    }
}
