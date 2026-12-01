package sn.isep.tprest.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import sn.isep.tprest.dto.UpdateUserRequest;

public class PasswordNotNullIfProvidedValidator
        implements ConstraintValidator<PasswordNotNullIfProvided, UpdateUserRequest> {

    @Override
    public boolean isValid(UpdateUserRequest request, ConstraintValidatorContext context) {
        if (request == null || !request.isPasswordProvided() || request.getPassword() != null) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("password")
                .addConstraintViolation();
        return false;
    }
}
