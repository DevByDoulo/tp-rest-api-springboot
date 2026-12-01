package sn.isep.tprest.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Au plus deux chiffres après la virgule, en comptant les zéros écrits : 1.230 est refusé (pas d'arrondi).
 */
@Documented
@Constraint(validatedBy = MaxTwoDecimalsValidator.class)
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT, ElementType.PARAMETER, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface MaxTwoDecimals {

    String message() default "Le prix doit comporter au plus deux chiffres après la virgule";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
