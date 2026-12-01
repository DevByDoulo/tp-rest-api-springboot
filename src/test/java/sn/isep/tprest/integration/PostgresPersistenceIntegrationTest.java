package sn.isep.tprest.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import sn.isep.tprest.AbstractIntegrationTest;
import sn.isep.tprest.entity.Product;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.exception.DatabaseErrors;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests PostgreSQL réels (base tp_rest_test) : mapping, contraintes, unicité et persistance,
 * en contournant volontairement les contrôles du service.
 */
class PostgresPersistenceIntegrationTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("PostgreSQL refuse deux emails normalisés identiques, même sans contrôle du service")
    void databaseRejectsDuplicateEmail() {
        userRepository.saveAndFlush(new User("Premier", "doublon@example.com", "$2a$10$fakehashfakehashfakehashfakehashfakehashfakehashfake", Role.USER));
        User second = new User("Second", "doublon@example.com", "$2a$10$fakehashfakehashfakehashfakehashfakehashfakehashfake", Role.USER);
        assertThatThrownBy(() -> userRepository.saveAndFlush(second))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(ex -> assertThat(DatabaseErrors.isEmailUniqueViolation((DataIntegrityViolationException) ex)).isTrue());
        assertThat(userRepository.findAll()).filteredOn(u -> u.getEmail().equals("doublon@example.com")).hasSize(1);
    }

    @Test
    @DisplayName("Une autre violation (prix <= 0) n'est pas confondue avec un conflit d'email")
    void otherConstraintIsNotEmailConflict() {
        assertThatThrownBy(() -> productRepository.saveAndFlush(new Product("Gratuit", null, BigDecimal.ZERO)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(ex -> assertThat(DatabaseErrors.isEmailUniqueViolation((DataIntegrityViolationException) ex)).isFalse());
    }

    @Test
    @DisplayName("La base refuse un email non normalisé (contrainte CHECK)")
    void databaseRejectsUppercaseEmail() {
        assertThatThrownBy(() -> userRepository.saveAndFlush(
                new User("Maj", "MAJ@example.com", "$2a$10$fakehashfakehashfakehashfakehashfakehashfakehashfake", Role.USER)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Mapping : rôle stocké par libellé, prix NUMERIC(12,2), contraintes présentes")
    void mappingAndConstraints() {
        productRepository.saveAndFlush(new Product("Clavier", null, new BigDecimal("12.34")));
        List<String> roles = jdbcTemplate.queryForList("SELECT role FROM users ORDER BY role", String.class);
        assertThat(roles).containsExactly("ADMIN", "USER");
        assertThat(jdbcTemplate.queryForObject("SELECT price::text FROM products", String.class)).isEqualTo("12.34");

        Map<String, Object> priceColumn = jdbcTemplate.queryForMap(
                "SELECT data_type, numeric_precision, numeric_scale, is_nullable FROM information_schema.columns "
                        + "WHERE table_name = 'products' AND column_name = 'price'");
        assertThat(priceColumn.get("data_type")).isEqualTo("numeric");
        assertThat(((Number) priceColumn.get("numeric_precision")).intValue()).isEqualTo(12);
        assertThat(((Number) priceColumn.get("numeric_scale")).intValue()).isEqualTo(2);
        assertThat(priceColumn.get("is_nullable")).isEqualTo("NO");

        List<String> constraints = jdbcTemplate.queryForList(
                "SELECT conname FROM pg_constraint WHERE conrelid IN ('users'::regclass, 'products'::regclass)", String.class);
        assertThat(constraints).contains("uk_users_email", "ck_users_email_lowercase", "ck_products_price_positive");
    }

    @Test
    @DisplayName("Les données écrites sont relues depuis PostgreSQL (persistance)")
    void dataIsPersisted() {
        Product saved = productRepository.saveAndFlush(new Product("Souris", "sans fil", new BigDecimal("0.01")));
        Map<String, Object> row = jdbcTemplate.queryForMap("SELECT name, description, price FROM products WHERE id = ?", saved.getId());
        assertThat(row.get("name")).isEqualTo("Souris");
        assertThat(row.get("description")).isEqualTo("sans fil");
        assertThat((BigDecimal) row.get("price")).isEqualByComparingTo("0.01");
        String hash = jdbcTemplate.queryForObject("SELECT password_hash FROM users WHERE email = 'user@example.com'", String.class);
        assertThat(hash).startsWith("$2").hasSize(60);
    }
}
