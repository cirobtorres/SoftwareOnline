package br.com.softwareonline.store.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.List;

public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        List<String> missing = PasswordPolicy.missing(value);
        if (missing.isEmpty()) {
            return true;
        }
        // The message lists exactly what is missing. The text is fixed (never the password), so it
        // is safe as a message template
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(PasswordPolicy.message(missing)).addConstraintViolation();
        return false;
    }
}
