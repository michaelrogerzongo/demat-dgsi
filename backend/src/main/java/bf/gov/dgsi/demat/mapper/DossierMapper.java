package bf.gov.dgsi.demat.mapper;

import bf.gov.dgsi.demat.dto.DossierDto;
import bf.gov.dgsi.demat.dossier.ChampValeur;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.repo.ChampValeurRepository;
import org.springframework.stereotype.Component;

import java.util.Comparator;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class DossierMapper {

    private final ChampValeurRepository champValeurRepository;
    private final ChampValeurMapper champValeurMapper;

    public DossierMapper(ChampValeurRepository champValeurRepository, ChampValeurMapper champValeurMapper) {
        this.champValeurRepository = champValeurRepository;
        this.champValeurMapper = champValeurMapper;
    }

    public DossierDto toDto(Dossier entity) {
        if (entity == null) return null;
        DossierDto dto = new DossierDto();
        dto.setId(entity.getId());
        dto.setRevision(entity.getRevision());
        dto.setReference(entity.getReference());
        if (entity.getProcedureVersion() != null) {
            dto.setProcedureVersionId(entity.getProcedureVersion().getId());
            if (entity.getProcedureVersion().getProcedure() != null) {
                dto.setProcedureCode(entity.getProcedureVersion().getProcedure().getCode());
            }
        }
        dto.setUsagerId(entity.getUsagerId());
        dto.setUsagerNom(entity.getUsagerNom());
        dto.setUsagerEmail(entity.getUsagerEmail());
        dto.setUsagerTelephone(entity.getUsagerTelephone());
        dto.setStatut(entity.getStatut());
        if (entity.getOperationCourante() != null) {
            dto.setOperationCouranteId(entity.getOperationCourante().getId());
        }
        dto.setDateDepot(entity.getDateDepot());
        dto.setDateDerniereModification(entity.getDateDerniereModification());
        dto.setDateCloture(entity.getDateCloture());
        dto.setMotifRejet(entity.getMotifRejet());
        dto.setAgentInstructeurId(entity.getAgentInstructeurId());
        dto.setAgentInstructeurNom(entity.getAgentInstructeurNom());
        if (entity.getId() != null) {
            var valeurs = champValeurRepository.findByDossierIdAndCouranteTrue(entity.getId()).stream()
                    .sorted(Comparator.comparing(v -> v.getChamp() == null ? 0 : v.getChamp().getOrdre()))
                    .toList();
            dto.setChampValeurs(champValeurMapper.toDtoList(valeurs));
        }
        return dto;
    }

    public List<DossierDto> toDtoList(List<Dossier> entities) {
        if (entities == null) return null;
        return entities.stream().map(this::toDto).collect(Collectors.toList());
    }
}
