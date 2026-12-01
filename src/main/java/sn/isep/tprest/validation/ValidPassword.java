package sn.isep.tprest.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Mot de passe : au moins 8 et au plus 72 caractères Unicode (points de code), contenu conservé tel quel.
 * BCrypt ne prend en compte que 72 octets : un mot de passe dont l'encodage UTF-8 dépasse 72 octets est refusé.
 * null est considéré valide ici (la présence est contrôlée par @NotNull ou par la règle du PUT).
 */
@Documented
@Constraint(validatedBy = ValidPasswordValidator.class)
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT, ElementType.PARAMETER, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPassword {

    String message() default "Mot de passe invalide";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
