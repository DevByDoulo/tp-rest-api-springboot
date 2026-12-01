package sn.isep.tprest.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Sur un PUT utilisateur : password peut être omis, mais s'il est présent il ne doit pas être null. */
@Documented
@Constraint(validatedBy = PasswordNotNullIfProvidedValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface PasswordNotNullIfProvided {

    String message() default "Le mot de passe ne peut pas être null lorsqu'il est fourni";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
