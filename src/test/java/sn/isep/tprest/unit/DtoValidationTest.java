package sn.isep.tprest.unit;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import sn.isep.tprest.dto.ProductRequest;
import sn.isep.tprest.dto.RegisterRequest;
import sn.isep.tprest.dto.UpdateUserRequest;
import sn.isep.tprest.entity.Role;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests unitaires des règles de normalisation et de validation des DTO. */
class DtoValidationTest {

    private static Validator validator;
    private static Locale previous;
    private final ObjectMapper mapper = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    @BeforeAll
    static void setUp() {
        previous = Locale.getDefault();
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @AfterAll
    static void tearDown() {
        Locale.setDefault(previous);
    }

    private static <T> Set<String> invalidFields(T bean) {
        Set<ConstraintViolation<T>> violations = validator.validate(bean);
        return violations.stream().map(v -> v.getPropertyPath().toString())
                .collect(java.util.stream.Collectors.toSet());
    }

    @Test
    void namesAndEmailsAreNormalizedBeforeValidation() {
        RegisterRequest r = new RegisterRequest("  Clavier  ", "  Awa.DIOP@Example.COM ", "  pass word  ");
        assertThat(r.name()).isEqualTo("Clavier");
        assertThat(r.email()).isEqualTo("awa.diop@example.com");
        assertThat(r.password()).isEqualTo("  pass word  ");
        assertThat(invalidFields(r)).isEmpty();
    }

    @Test
    void emailLowercaseIsLocaleIndependent() {
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        RegisterRequest r = new RegisterRequest("Nom", "ILKER@EXAMPLE.COM", "Valid-pass-1");
        assertThat(r.email()).isEqualTo("ilker@example.com");
        Locale.setDefault(previous);
    }

    @Test
    void passwordLengthCountsUnicodeCharacters() {
        // 8 caractères dont un emoji (2 unités UTF-16) : valide ; 7 points de code : invalide
        assertThat(invalidFields(new RegisterRequest("Nom", "a@example.com", "abcdef😀g"))).isEmpty();
        assertThat(invalidFields(new RegisterRequest("Nom", "a@example.com", "abcde😀g"))).contains("password");
        assertThat(invalidFields(new RegisterRequest("Nom", "a@example.com", "1234567"))).contains("password");
        assertThat(invalidFields(new RegisterRequest("Nom", "a@example.com", "x".repeat(72)))).isEmpty();
        assertThat(invalidFields(new RegisterRequest("Nom", "a@example.com", "x".repeat(73)))).contains("password");
    }

    @Test
    void priceScaleIsCheckedWithoutRounding() throws Exception {
        ProductRequest p1230 = mapper.readValue("{\"name\":\"Clavier\",\"price\":1.230}", ProductRequest.class);
        assertThat(p1230.price().scale()).isEqualTo(3);
        assertThat(invalidFields(p1230)).contains("price");
        assertThat(invalidFields(new ProductRequest("Clavier", null, new BigDecimal("1.234")))).contains("price");
        assertThat(invalidFields(new ProductRequest("Clavier", null, new BigDecimal("12.34")))).isEmpty();
        assertThat(invalidFields(new ProductRequest("Clavier", null, new BigDecimal("0.01")))).isEmpty();
        assertThat(invalidFields(new ProductRequest("Clavier", null, BigDecimal.ZERO))).contains("price");
    }

    @Test
    void descriptionIsNotTruncated() {
        ProductRequest p = new ProductRequest("Clavier", "d".repeat(1001), BigDecimal.ONE);
        assertThat(p.description()).hasSize(1001);
        assertThat(invalidFields(p)).contains("description");
    }

    @Test
    void updatePasswordAbsentVersusNull() throws Exception {
        UpdateUserRequest omitted = mapper.readValue(
                "{\"name\":\"Nom\",\"email\":\"a@example.com\",\"role\":\"USER\"}", UpdateUserRequest.class);
        assertThat(omitted.isPasswordProvided()).isFalse();
        assertThat(invalidFields(omitted)).isEmpty();

        UpdateUserRequest explicitNull = mapper.readValue(
                "{\"name\":\"Nom\",\"email\":\"a@example.com\",\"role\":\"USER\",\"password\":null}", UpdateUserRequest.class);
        assertThat(explicitNull.isPasswordProvided()).isTrue();
        assertThat(invalidFields(explicitNull)).containsExactly("password");

        UpdateUserRequest valid = mapper.readValue(
                "{\"name\":\"Nom\",\"email\":\"a@example.com\",\"role\":\"ADMIN\",\"password\":\"Valid-pass-1\"}",
                UpdateUserRequest.class);
        assertThat(valid.getRole()).isEqualTo(Role.ADMIN);
        assertThat(invalidFields(valid)).isEmpty();
    }
}
