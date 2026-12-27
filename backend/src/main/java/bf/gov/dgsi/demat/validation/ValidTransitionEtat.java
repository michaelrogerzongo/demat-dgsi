package bf.gov.dgsi.demat.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.*;

@Target({ElementType.TYPE, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = TransitionEtatValidator.class)
@Documented
public @interface ValidTransitionEtat {
    String message() default "Transition d'état non autorisée";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}