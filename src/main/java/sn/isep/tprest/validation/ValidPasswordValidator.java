package sn.isep.tprest.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.nio.charset.StandardCharsets;

public class ValidPasswordValidator implements ConstraintValidator<ValidPassword, String> {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 72;
    public static final int MAX_BCRYPT_BYTES = 72;

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        int length = value.codePointCount(0, value.length());
        String message = null;
        if (length < MIN_LENGTH) {
            message = "Le mot de passe doit contenir au moins " + MIN_LENGTH + " caractères";
        } else if (length > MAX_LENGTH) {
            message = "Le mot de passe doit contenir au plus " + MAX_LENGTH + " caractères";
        } else if (value.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_BYTES) {
            message = "Le mot de passe ne doit pas dépasser " + MAX_BCRYPT_BYTES + " octets en UTF-8 (limite BCrypt)";
        }
        if (message == null) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
        return false;
    }
}
