package bf.gov.dgsi.demat.validation;

import bf.gov.dgsi.demat.dto.TransitionEtatDto;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class TransitionEtatValidator implements ConstraintValidator<ValidTransitionEtat, TransitionEtatDto> {

    private static final String[] ETATS_AUTHORISES = {"BROUILLON", "EN_COURS", "EN_INSTRUCTION", "VALIDE", "REJETE", "CLOTURE", "ANNULE"};

    @Override
    public boolean isValid(TransitionEtatDto dto, ConstraintValidatorContext context) {
        if (dto == null || dto.getNouveauStatut() == null) {
            return false;
        }

        // Vérifier que l'état cible est dans la liste autorisée
        for (String etatAutorise : ETATS_AUTHORISES) {
            if (etatAutorise.equals(dto.getNouveauStatut())) {
                return true;
            }
        }

        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate("État '" + dto.getNouveauStatut() + "' non autorisé")
                .addPropertyNode("nouveauStatut")
                .addConstraintViolation();
        return false;
    }
}