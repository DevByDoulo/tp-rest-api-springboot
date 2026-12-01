package sn.isep.tprest.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;
import sn.isep.tprest.AbstractIntegrationTest;
import sn.isep.tprest.entity.Product;

import java.math.BigDecimal;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** CRUD des produits, droits USER/ADMIN et cas de validation (POST et PUT). */
class ProductIntegrationTest extends AbstractIntegrationTest {

    private static final String S100 = "p".repeat(100);
    private static final String S101 = "p".repeat(101);

    @Test
    @DisplayName("ADMIN : créer, lister, consulter, modifier, supprimer ; puis 404")
    void adminCrud() throws Exception {
        mvc.perform(withToken(get("/api/products"), adminToken))
                .andExpect(status().isOk()).andExpect(content().json("[]"));

        MvcResult created = mvc.perform(json(withToken(post("/api/products"), adminToken),
                        "{\"name\":\"  Clavier  \",\"description\":\"AZERTY\",\"price\":12.34}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Clavier"))
                .andExpect(jsonPath("$.price").value(12.34))
                .andReturn();
        long id = body(created).get("id").asLong();
        assertThat(created.getResponse().getHeader(HttpHeaders.LOCATION)).endsWith("/api/products/" + id);

        mvc.perform(withToken(get("/api/products"), adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(withToken(get("/api/products/" + id), adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.description").value("AZERTY"));

        mvc.perform(json(withToken(put("/api/products/" + id), adminToken), "{\"name\":\"Clavier pro\",\"price\":20}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Clavier pro"))
                .andExpect(jsonPath("$.description").doesNotExist());
        Product updated = productRepository.findById(id).orElseThrow();
        assertThat(updated.getDescription()).isNull();
        assertThat(updated.getPrice()).isEqualByComparingTo("20");

        mvc.perform(withToken(delete("/api/products/" + id), adminToken))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(withToken(get("/api/products/" + id), adminToken))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        mvc.perform(withToken(delete("/api/products/" + id), adminToken)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("USER : lecture autorisée, écritures refusées en 403 sans changer la base")
    void userCanOnlyRead() throws Exception {
        Product p = productRepository.saveAndFlush(new Product("Écran", "27 pouces", new BigDecimal("199.99")));
        mvc.perform(withToken(get("/api/products"), userToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Écran"));
        mvc.perform(withToken(get("/api/products/" + p.getId()), userToken)).andExpect(status().isOk());

        mvc.perform(json(withToken(post("/api/products"), userToken), "{\"name\":\"Pirate\",\"price\":1}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        mvc.perform(json(withToken(put("/api/products/" + p.getId()), userToken), "{\"name\":\"Pirate\",\"price\":1}"))
                .andExpect(status().isForbidden());
        mvc.perform(withToken(delete("/api/products/" + p.getId()), userToken)).andExpect(status().isForbidden());

        assertThat(productRepository.count()).isEqualTo(1);
        Product unchanged = productRepository.findById(p.getId()).orElseThrow();
        assertThat(unchanged.getName()).isEqualTo("Écran");
        assertThat(unchanged.getPrice()).isEqualByComparingTo("199.99");
    }

    @Test
    @DisplayName("Sans token : 401 sur toutes les routes produits")
    void anonymousGets401() throws Exception {
        mvc.perform(get("/api/products")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/products/1")).andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/products"), "{\"name\":\"X1\",\"price\":1}")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Identifiant absent : 404 ; identifiant mal formé : 400 ; PUT ne crée pas")
    void notFoundAndMalformedId() throws Exception {
        String valid = "{\"name\":\"Clavier\",\"price\":1}";
        mvc.perform(withToken(get("/api/products/999999"), adminToken)).andExpect(status().isNotFound());
        mvc.perform(json(withToken(put("/api/products/999999"), adminToken), valid)).andExpect(status().isNotFound());
        mvc.perform(withToken(delete("/api/products/999999"), adminToken)).andExpect(status().isNotFound());
        assertThat(productRepository.count()).isZero();

        mvc.perform(withToken(get("/api/products/abc"), adminToken))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.id").exists());
        mvc.perform(json(withToken(put("/api/products/abc"), adminToken), valid)).andExpect(status().isBadRequest());
        mvc.perform(withToken(delete("/api/products/1.5"), adminToken)).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Le client ne fixe pas l'identifiant ; JSON illisible : 400")
    void idInBodyAndMalformedJson() throws Exception {
        mvc.perform(json(withToken(post("/api/products"), adminToken), "{\"id\":42,\"name\":\"Clavier\",\"price\":1}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.id").exists());
        mvc.perform(json(withToken(post("/api/products"), adminToken), "{\"name\":\"Clavier\",\"price\":"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        mvc.perform(json(withToken(post("/api/products"), adminToken), "{\"name\":\"Clavier\",\"price\":\"abc\"}"))
                .andExpect(status().isBadRequest());
        assertThat(productRepository.count()).isZero();
    }

    @Test
    @DisplayName("Prix enregistré exactement, sans perte de précision")
    void priceStoredExactly() throws Exception {
        MvcResult r = mvc.perform(json(withToken(post("/api/products"), adminToken),
                "{\"name\":\"Câble\",\"price\":9999999999.99}")).andExpect(status().isCreated()).andReturn();
        long id = body(r).get("id").asLong();
        String stored = jdbcTemplate.queryForObject("SELECT price::text FROM products WHERE id = ?", String.class, id);
        assertThat(stored).isEqualTo("9999999999.99");
    }

    // ---------- Cas de validation du tableau X.3 (POST et PUT) ----------

    static Stream<Arguments> validBodies() {
        return Stream.of(
                Arguments.of("nom 2 caractères", "{\"name\":\"ab\",\"price\":1}", "ab", "1"),
                Arguments.of("nom 100 caractères", "{\"name\":\"" + S100 + "\",\"price\":1}", S100, "1"),
                Arguments.of("espaces retirés avant contrôle", "{\"name\":\"  Clavier  \",\"price\":1}", "Clavier", "1"),
                Arguments.of("nom 100 + espaces", "{\"name\":\"   " + S100 + "   \",\"price\":1}", S100, "1"),
                Arguments.of("description absente", "{\"name\":\"Clavier\",\"price\":1}", "Clavier", "1"),
                Arguments.of("description null", "{\"name\":\"Clavier\",\"description\":null,\"price\":1}", "Clavier", "1"),
                Arguments.of("description vide", "{\"name\":\"Clavier\",\"description\":\"\",\"price\":1}", "Clavier", "1"),
                Arguments.of("description 1000", "{\"name\":\"Clavier\",\"description\":\"" + "d".repeat(1000) + "\",\"price\":1}", "Clavier", "1"),
                Arguments.of("prix 0.01", "{\"name\":\"Clavier\",\"price\":0.01}", "Clavier", "0.01"),
                Arguments.of("prix 1", "{\"name\":\"Clavier\",\"price\":1}", "Clavier", "1"),
                Arguments.of("prix 12.34", "{\"name\":\"Clavier\",\"price\":12.34}", "Clavier", "12.34"));
    }

    @ParameterizedTest(name = "POST valide : {0}")
    @MethodSource("validBodies")
    void postValid(String label, String body, String expectedName, String expectedPrice) throws Exception {
        MvcResult r = mvc.perform(json(withToken(post("/api/products"), adminToken), body))
                .andExpect(status().isCreated()).andReturn();
        Product saved = productRepository.findById(body(r).get("id").asLong()).orElseThrow();
        assertThat(saved.getName()).isEqualTo(expectedName);
        assertThat(saved.getPrice()).isEqualByComparingTo(expectedPrice);
    }

    @ParameterizedTest(name = "PUT valide : {0}")
    @MethodSource("validBodies")
    void putValid(String label, String body, String expectedName, String expectedPrice) throws Exception {
        Product p = productRepository.saveAndFlush(new Product("Initial", "desc", new BigDecimal("5.00")));
        mvc.perform(json(withToken(put("/api/products/" + p.getId()), adminToken), body)).andExpect(status().isOk());
        Product saved = productRepository.findById(p.getId()).orElseThrow();
        assertThat(saved.getName()).isEqualTo(expectedName);
        assertThat(saved.getPrice()).isEqualByComparingTo(expectedPrice);
    }

    static Stream<Arguments> invalidBodies() {
        return Stream.of(
                Arguments.of("nom absent", "{\"price\":1}", "name"),
                Arguments.of("nom null", "{\"name\":null,\"price\":1}", "name"),
                Arguments.of("nom vide", "{\"name\":\"\",\"price\":1}", "name"),
                Arguments.of("nom uniquement espaces", "{\"name\":\"     \",\"price\":1}", "name"),
                Arguments.of("nom 1 caractère après nettoyage", "{\"name\":\"  a  \",\"price\":1}", "name"),
                Arguments.of("nom 101 caractères", "{\"name\":\"" + S101 + "\",\"price\":1}", "name"),
                Arguments.of("description 1001", "{\"name\":\"Clavier\",\"description\":\"" + "d".repeat(1001) + "\",\"price\":1}", "description"),
                Arguments.of("prix absent", "{\"name\":\"Clavier\"}", "price"),
                Arguments.of("prix null", "{\"name\":\"Clavier\",\"price\":null}", "price"),
                Arguments.of("prix zéro", "{\"name\":\"Clavier\",\"price\":0}", "price"),
                Arguments.of("prix négatif", "{\"name\":\"Clavier\",\"price\":-1}", "price"),
                Arguments.of("prix 1.234", "{\"name\":\"Clavier\",\"price\":1.234}", "price"),
                Arguments.of("prix 1.230", "{\"name\":\"Clavier\",\"price\":1.230}", "price"));
    }

    @ParameterizedTest(name = "POST invalide : {0}")
    @MethodSource("invalidBodies")
    void postInvalid(String label, String body, String field) throws Exception {
        mvc.perform(json(withToken(post("/api/products"), adminToken), body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Données invalides"))
                .andExpect(jsonPath("$.errors." + field).exists());
        assertThat(productRepository.count()).isZero();
    }

    @ParameterizedTest(name = "PUT invalide : {0}")
    @MethodSource("invalidBodies")
    void putInvalid(String label, String body, String field) throws Exception {
        Product p = productRepository.saveAndFlush(new Product("Initial", "desc", new BigDecimal("5.00")));
        mvc.perform(json(withToken(put("/api/products/" + p.getId()), adminToken), body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + field).exists());
        Product unchanged = productRepository.findById(p.getId()).orElseThrow();
        assertThat(unchanged.getName()).isEqualTo("Initial");
        assertThat(unchanged.getDescription()).isEqualTo("desc");
        assertThat(unchanged.getPrice()).isEqualByComparingTo("5.00");
    }

    @Test
    @DisplayName("Message d'erreur du prix conforme à l'exemple du sujet")
    void priceErrorFormat() throws Exception {
        mvc.perform(json(withToken(post("/api/products"), adminToken), "{\"name\":\"Clavier\",\"price\":-3}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(toJson(Map.of("status", 400, "message", "Données invalides",
                        "errors", Map.of("price", "Le prix doit être strictement positif")))))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, org.hamcrest.Matchers.containsString("json")))
                .andExpect(jsonPath("$.path", endsWith("/api/products")));
    }
}
