package sn.isep.tprest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.repository.ProductRepository;
import sn.isep.tprest.repository.UserRepository;
import sn.isep.tprest.security.JwtService;

import java.security.SecureRandom;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Base des tests d'intégration : contexte Spring complet, sécurité réelle, PostgreSQL réel
 * dans une base SÉPARÉE de la démonstration (TEST_DB_URL, ex. jdbc:postgresql://localhost:5432/tp_rest_test).
 * La clé JWT de test est générée aléatoirement (32 octets) à chaque exécution : aucune clé en dur.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    protected static final String ADMIN_PASSWORD = "Admin-Test-Pass-1";
    protected static final String USER_PASSWORD = "User-Test-Pass-1";

    protected static final byte[] TEST_KEY = randomKey();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> required("TEST_DB_URL"));
        registry.add("spring.datasource.username", () -> required("TEST_DB_USERNAME"));
        registry.add("spring.datasource.password", () -> required("TEST_DB_PASSWORD"));
        registry.add("app.jwt.secret-base64", () -> Base64.getEncoder().encodeToString(TEST_KEY));
        registry.add("app.jwt.ttl-seconds", () -> "900");
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper objectMapper;
    @Autowired protected UserRepository userRepository;
    @Autowired protected ProductRepository productRepository;
    @Autowired protected PasswordEncoder passwordEncoder;
    @Autowired protected JwtService jwtService;
    @Autowired protected JdbcTemplate jdbcTemplate;

    protected User admin;
    protected User user;
    protected String adminToken;
    protected String userToken;

    @BeforeEach
    void resetDatabase() {
        productRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
        admin = saveUser("Admin Test", "admin@example.com", ADMIN_PASSWORD, Role.ADMIN);
        user = saveUser("User Test", "user@example.com", USER_PASSWORD, Role.USER);
        adminToken = jwtService.generateToken(admin);
        userToken = jwtService.generateToken(user);
    }

    protected User saveUser(String name, String email, String rawPassword, Role role) {
        return userRepository.saveAndFlush(new User(name, email, passwordEncoder.encode(rawPassword), role));
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }

    protected MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder builder, String token) {
        return builder.header(HttpHeaders.AUTHORIZATION, bearer(token));
    }

    protected MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    protected String toJson(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    protected JsonNode body(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    /** Aucune réponse ne doit contenir de hachage BCrypt ni les secrets indiqués (mots de passe, tokens). */
    protected static void assertNoSecrets(MvcResult result, String... secrets) throws Exception {
        String content = result.getResponse().getContentAsString();
        assertThat(content).doesNotContain("$2a$").doesNotContain("$2b$").doesNotContain("$2y$");
        for (String secret : secrets) {
            assertThat(content).doesNotContain(secret);
        }
    }

    /** Une réponse de succès ne contient aucun champ password / passwordHash. */
    protected static void assertNoPasswordField(MvcResult result) throws Exception {
        assertNoSecrets(result);
        assertThat(result.getResponse().getContentAsString()).doesNotContainIgnoringCase("password");
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            value = System.getProperty(name);
        }
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Variable " + name + " manquante : les tests d'intégration utilisent "
                    + "une base PostgreSQL dédiée (voir README, section Tests).");
        }
        return value;
    }

    private static byte[] randomKey() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return key;
    }
}
