package sn.isep.tprest.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.math.BigDecimal;

public class MaxTwoDecimalsValidator implements ConstraintValidator<MaxTwoDecimals, BigDecimal> {

    @Override
    public boolean isValid(BigDecimal value, ConstraintValidatorContext context) {
        // scale() reflète exactement l'écriture JSON reçue : "1.230" a une échelle de 3.
        return value == null || value.scale() <= 2;
    }
}
