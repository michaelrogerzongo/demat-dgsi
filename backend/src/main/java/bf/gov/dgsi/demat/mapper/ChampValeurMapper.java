package bf.gov.dgsi.demat.mapper;

import bf.gov.dgsi.demat.dossier.ChampValeur;
import bf.gov.dgsi.demat.dto.ChampValeurDto;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class ChampValeurMapper {

    public ChampValeurDto toDto(ChampValeur entity) {
        if (entity == null) return null;
        ChampValeurDto dto = new ChampValeurDto();
        dto.setId(entity.getId());
        if (entity.getDossier() != null) dto.setDossierId(entity.getDossier().getId());
        if (entity.getChamp() != null) dto.setChampId(entity.getChamp().getId());
        if (entity.getOperation() != null) dto.setOperationId(entity.getOperation().getId());
        if (entity.getChamp() != null) {
            dto.setChampCode(entity.getChamp().getCode());
            dto.setChampLibelle(entity.getChamp().getLibelle());
            dto.setChampType(entity.getChamp().getTypeChamp() == null ? null : entity.getChamp().getTypeChamp().name());
            dto.setChampOrdre(entity.getChamp().getOrdre());
        }
        dto.setValeurText(entity.getValeurText());
        dto.setValeurNombre(entity.getValeurNombre());
        dto.setValeurDate(entity.getValeurDate());
        dto.setValeurBoolean(entity.getValeurBoolean());
        dto.setValeurJson(entity.getValeurJson());
        dto.setFichierNom(entity.getFichierNom());
        dto.setFichierType(entity.getFichierType());
        dto.setFichierTaille(entity.getFichierTaille());
        dto.setDateCreation(entity.getDateCreation());
        dto.setDateModification(entity.getDateModification());
        dto.setModifiePar(entity.getModifiePar());
        dto.setCourante(entity.getCourante());
        return dto;
    }

    public List<ChampValeurDto> toDtoList(List<ChampValeur> entities) {
        if (entities == null) return null;
        return entities.stream().map(this::toDto).collect(Collectors.toList());
    }
}
