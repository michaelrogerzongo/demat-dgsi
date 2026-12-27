package bf.gov.dgsi.demat.mapper;

import bf.gov.dgsi.demat.acte.ActeDelivre;
import bf.gov.dgsi.demat.dto.ActeDelivreDto;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class ActeMapper {

    public ActeDelivreDto toDto(ActeDelivre entity) {
        if (entity == null) return null;
        ActeDelivreDto dto = new ActeDelivreDto();
        dto.setId(entity.getId());
        if (entity.getDossier() != null) {
            dto.setDossierId(entity.getDossier().getId());
        }
        dto.setTypeActe(entity.getTypeActe());
        dto.setReference(entity.getReference());
        dto.setLibelle(entity.getLibelle());
        dto.setContenuJson(entity.getContenuJson());
        dto.setFichierNom(entity.getFichierNom());
        dto.setFichierType(entity.getFichierType());
        dto.setFichierTaille(entity.getFichierTaille());
        dto.setDateDelivrance(entity.getDateDelivrance());
        dto.setDateExpiration(entity.getDateExpiration());
        dto.setAgentDelivreurId(entity.getAgentDelivreurId());
        dto.setAgentDelivreurNom(entity.getAgentDelivreurNom());
        dto.setStatut(entity.getStatut());
        dto.setMotifRevocation(entity.getMotifRevocation());
        return dto;
    }

    public List<ActeDelivreDto> toDtoList(List<ActeDelivre> entities) {
        if (entities == null) return null;
        return entities.stream().map(this::toDto).collect(Collectors.toList());
    }
}
