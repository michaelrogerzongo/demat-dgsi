package bf.gov.dgsi.demat.mapper;

import bf.gov.dgsi.demat.dto.ProcedureDto;
import bf.gov.dgsi.demat.dto.ProcedureVersionDto;
import bf.gov.dgsi.demat.dto.OperationDto;
import bf.gov.dgsi.demat.dto.ChampDto;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.StatutVersion;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Champ;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class CatalogueMapper {

    public ProcedureDto toDto(Procedure entity) {
        if (entity == null) return null;
        ProcedureDto dto = new ProcedureDto();
        dto.setOrganisationNom(entity.getOrganisation() == null ? null : entity.getOrganisation().getNom());
        dto.setId(entity.getId());
        dto.setCode(entity.getCode());
        dto.setLibelle(entity.getLibelle());
        dto.setDescription(entity.getDescription());
        dto.setActive(entity.getActive());
        return dto;
    }

    public ProcedureVersionDto toDto(ProcedureVersion entity) {
        if (entity == null) return null;
        ProcedureVersionDto dto = new ProcedureVersionDto();
        dto.setId(entity.getId());
        dto.setVersionNumero(entity.getVersionNumero());
        dto.setLibelle(entity.getLibelle());
        dto.setDescription(entity.getDescription());
        dto.setDateDebutValidite(entity.getDateDebutValidite());
        dto.setDateFinValidite(entity.getDateFinValidite());
        dto.setActive(entity.getStatut() == StatutVersion.EN_VIGUEUR);
        return dto;
    }

    public OperationDto toDto(Operation entity) {
        if (entity == null) return null;
        OperationDto dto = new OperationDto();
        dto.setId(entity.getId());
        dto.setCode(entity.getCode());
        dto.setLibelle(entity.getLibelle());
        dto.setDescription(entity.getDescription());
        dto.setOrdre(entity.getOrdre());
        dto.setTypeOperation(entity.getTypeOperation());
        dto.setEstObligatoire(entity.getEstObligatoire());
        dto.setActive(entity.getActive());
        return dto;
    }

    public ChampDto toDto(Champ entity) {
        if (entity == null) return null;
        ChampDto dto = new ChampDto();
        dto.setId(entity.getId());
        dto.setCode(entity.getCode());
        dto.setLibelle(entity.getLibelle());
        dto.setDescription(entity.getDescription());
        dto.setTypeChamp(entity.getTypeChamp() != null ? entity.getTypeChamp().name() : null);
        dto.setOptionsJson(entity.getOptionsJson());
        dto.setValidationRegex(entity.getValidationRegex());
        dto.setValidationMessage(entity.getValidationMessage());
        dto.setOrdre(entity.getOrdre());
        dto.setEstObligatoire(entity.getEstObligatoire());
        dto.setEstVisible(entity.getEstVisible());
        dto.setEstEnLigne(entity.getEstEnLigne());
        dto.setValeurDefaut(entity.getValeurDefaut());
        dto.setAideContextuelle(entity.getAideContextuelle());
        dto.setActive(entity.getActive());
        if (entity.getOperation() != null) {
            dto.setOperationId(entity.getOperation().getId());
            dto.setOperationCode(entity.getOperation().getCode());
        }
        return dto;
    }

    public List<ProcedureDto> toProcedureDtoList(List<Procedure> entities) {
        if (entities == null) return null;
        return entities.stream().map(this::toDto).collect(Collectors.toList());
    }

    public List<ProcedureVersionDto> toProcedureVersionDtoList(List<ProcedureVersion> entities) {
        if (entities == null) return null;
        return entities.stream().map(this::toDto).collect(Collectors.toList());
    }

    public List<OperationDto> toOperationDtoList(List<Operation> entities) {
        if (entities == null) return null;
        return entities.stream().map(this::toDto).collect(Collectors.toList());
    }

    public List<ChampDto> toChampDtoList(List<Champ> entities) {
        if (entities == null) return null;
        return entities.stream().map(this::toDto).collect(Collectors.toList());
    }
}