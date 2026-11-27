package br.com.softwareonline.store.auth;

import br.com.softwareonline.store.dto.auth.ChangePasswordRequest;
import br.com.softwareonline.store.validation.PasswordPolicy;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordPolicyTest {

    @ParameterizedTest
    @ValueSource(strings = {"Abcdef1!", "Senha#2026", "Xy9_zzzzzzzzzzzz"})
    void acceptsPasswordsThatMeetEveryRule(String password) {
        assertThat(PasswordPolicy.missing(password)).isEmpty();
    }

    @Test
    void listsEveryMissingRequirementInPortuguese() {
        assertThat(PasswordPolicy.missing("abc")).containsExactly(
                "entre 8 e 16 caracteres", "uma letra maiúscula", "um número", "um caractere especial (ex.: ! @ # $ %)");
        assertThat(PasswordPolicy.missing("Abcdefg1!Abcdefg1")).containsExactly("entre 8 e 16 caracteres"); // 17
        assertThat(PasswordPolicy.missing(null)).hasSize(5);
    }

    @Test
    void spaceIsNotTheSpecialCharacterButAccentedLettersAre() {
        // Same rule as web/lib/admin/password.ts: special = not an ASCII letter, digit or space
        assertThat(PasswordPolicy.missing("Abcdef1 ")).containsExactly("um caractere especial (ex.: ! @ # $ %)");
        assertThat(PasswordPolicy.missing("Abcdef1ç")).isEmpty();
    }

    @Test
    void beanValidationUsesThePolicyMessage() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Set<ConstraintViolation<ChangePasswordRequest>> violations =
                    factory.getValidator().validate(new ChangePasswordRequest("atual", "abcdefgh"));
            assertThat(violations).singleElement().satisfies(violation -> {
                assertThat(violation.getPropertyPath().toString()).isEqualTo("newPassword");
                assertThat(violation.getMessage()).isEqualTo(
                        "A senha precisa ter: uma letra maiúscula, um número, um caractere especial (ex.: ! @ # $ %).");
            });
        }
    }
}
