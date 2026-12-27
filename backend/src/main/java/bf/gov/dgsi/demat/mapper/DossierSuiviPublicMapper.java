package bf.gov.dgsi.demat.mapper;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dto.DossierSuiviPublicDto;

import java.util.List;

public class DossierSuiviPublicMapper {

    /** Ce que montre le numéro seul : l'état et les dates, rien de personnel. */
    public static DossierSuiviPublicDto toResume(Dossier dossier) {
        DossierSuiviPublicDto dto = new DossierSuiviPublicDto();
        dto.setReference(dossier.getReference());
        dto.setStatut(dossier.getStatut());
        dto.setDateDepot(dossier.getDateDepot());
        dto.setDateDerniereModification(dossier.getDateDerniereModification());
        return dto;
    }

    public static DossierSuiviPublicDto toDto(Dossier dossier, List<HistoriqueOperation> hist) {
        DossierSuiviPublicDto dto = toResume(dossier);
        dto.setCodeVerifie(true);
        dto.setAgentInstructeurNom(dossier.getAgentInstructeurNom());
        if (hist != null && !hist.isEmpty()) {
            HistoriqueOperation derniere = hist.get(hist.size() - 1);
            if (derniere.getDecision() != null) {
                dto.setDerniereDecision(derniere.getDecision().name());
                dto.setDernierCommentaire(derniere.getCommentaire());
                dto.setDateDerniereDecision(derniere.getDateDecision());
            }
        }
        return dto;
    }
}
