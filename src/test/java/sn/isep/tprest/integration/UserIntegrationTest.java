package sn.isep.tprest.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;
import sn.isep.tprest.AbstractIntegrationTest;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** CRUD des utilisateurs (ADMIN), validations, unicité de l'email et gestion du mot de passe. */
class UserIntegrationTest extends AbstractIntegrationTest {

    /** Email valide de 254 caractères : partie locale 64, labels de domaine <= 63. */
    static final String EMAIL_254 = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(57) + ".com";
    static final String EMAIL_255 = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(58) + ".com";

    @Test
    @DisplayName("ADMIN : créer (USER et ADMIN), lister, consulter, modifier, supprimer")
    void adminCrud() throws Exception {
        assertThat(EMAIL_254).hasSize(254);
        assertThat(EMAIL_255).hasSize(255);

        MvcResult created = mvc.perform(json(withToken(post("/api/users"), adminToken),
                        "{\"name\":\" Moussa Ndiaye \",\"email\":\" Moussa@Example.com \",\"password\":\"Moussa-pass-1\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Moussa Ndiaye"))
                .andExpect(jsonPath("$.email").value("moussa@example.com"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andReturn();
        assertNoPasswordField(created);
        long id = body(created).get("id").asLong();
        assertThat(created.getResponse().getHeader(HttpHeaders.LOCATION)).endsWith("/api/users/" + id);
        User saved = userRepository.findById(id).orElseThrow();
        assertThat(passwordEncoder.matches("Moussa-pass-1", saved.getPasswordHash())).isTrue();

        MvcResult list = mvc.perform(withToken(get("/api/users"), adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3)).andReturn();
        assertNoPasswordField(list);
        MvcResult one = mvc.perform(withToken(get("/api/users/" + id), adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("moussa@example.com")).andReturn();
        assertNoPasswordField(one);

        MvcResult updated = mvc.perform(json(withToken(put("/api/users/" + id), adminToken),
                        "{\"name\":\"Moussa N.\",\"email\":\"moussa.n@example.com\",\"role\":\"USER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.email").value("moussa.n@example.com"))
                .andReturn();
        assertNoPasswordField(updated);

        mvc.perform(withToken(delete("/api/users/" + id), adminToken))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(withToken(get("/api/users/" + id), adminToken)).andExpect(status().isNotFound());
        mvc.perform(withToken(delete("/api/users/" + id), adminToken)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Utilisateur absent : 404 ; identifiant mal formé : 400 ; PUT ne crée pas")
    void notFound() throws Exception {
        long before = userRepository.count();
        mvc.perform(withToken(get("/api/users/999999"), adminToken))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        mvc.perform(json(withToken(put("/api/users/999999"), adminToken),
                "{\"name\":\"Fantôme\",\"email\":\"ghost@example.com\",\"role\":\"USER\",\"password\":\"Ghost-pass-1\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(withToken(get("/api/users/xyz"), adminToken)).andExpect(status().isBadRequest());
        assertThat(userRepository.count()).isEqualTo(before);
    }

    // ---------- Unicité de l'email ----------

    @Test
    @DisplayName("409 à la création, y compris après normalisation")
    void conflictOnCreate() throws Exception {
        long before = userRepository.count();
        mvc.perform(json(withToken(post("/api/users"), adminToken),
                        "{\"name\":\"Doublon\",\"email\":\"  USER@EXAMPLE.com  \",\"password\":\"Doublon-pass-1\",\"role\":\"USER\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errors.email").exists());
        assertThat(userRepository.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("409 en modification vers l'email d'un autre compte ; conservation de son propre email")
    void conflictOnUpdateAndKeepOwnEmail() throws Exception {
        mvc.perform(json(withToken(put("/api/users/" + user.getId()), adminToken),
                        "{\"name\":\"Renommé\",\"email\":\" Admin@Example.COM \",\"role\":\"USER\"}"))
                .andExpect(status().isConflict());
        User unchanged = userRepository.findById(user.getId()).orElseThrow();
        assertThat(unchanged.getName()).isEqualTo("User Test");
        assertThat(unchanged.getEmail()).isEqualTo("user@example.com");

        mvc.perform(json(withToken(put("/api/users/" + user.getId()), adminToken),
                        "{\"name\":\"Renommé\",\"email\":\" USER@example.com\",\"role\":\"USER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renommé"))
                .andExpect(jsonPath("$.email").value("user@example.com"));
    }

    // ---------- Mot de passe en modification ----------

    @Test
    @DisplayName("PUT sans password : le hachage existant est conservé (pas de re-hachage)")
    void omittedPasswordKeepsHash() throws Exception {
        String hashBefore = userRepository.findById(user.getId()).orElseThrow().getPasswordHash();
        mvc.perform(json(withToken(put("/api/users/" + user.getId()), adminToken),
                        "{\"name\":\"User Modifié\",\"email\":\"user@example.com\",\"role\":\"USER\"}"))
                .andExpect(status().isOk());
        User after = userRepository.findById(user.getId()).orElseThrow();
        assertThat(after.getPasswordHash()).isEqualTo(hashBefore);
        assertThat(after.getName()).isEqualTo("User Modifié");
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"user@example.com\",\"password\":\"" + USER_PASSWORD + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("PUT avec password fourni : nouveau hachage BCrypt")
    void providedPasswordIsHashed() throws Exception {
        String hashBefore = userRepository.findById(user.getId()).orElseThrow().getPasswordHash();
        MvcResult r = mvc.perform(json(withToken(put("/api/users/" + user.getId()), adminToken),
                        "{\"name\":\"User Test\",\"email\":\"user@example.com\",\"role\":\"USER\",\"password\":\"Changé-pass 42\"}"))
                .andExpect(status().isOk()).andReturn();
        assertNoSecrets(r, "Changé-pass 42");
        String hashAfter = userRepository.findById(user.getId()).orElseThrow().getPasswordHash();
        assertThat(hashAfter).isNotEqualTo(hashBefore).startsWith("$2");
        assertThat(passwordEncoder.matches("Changé-pass 42", hashAfter)).isTrue();
    }

    @Test
    @DisplayName("PUT avec password null, invalide ou rôle inconnu : 400 sans modification du compte")
    void invalidPutLeavesAccountUnchanged() throws Exception {
        User before = userRepository.findById(user.getId()).orElseThrow();
        String[] bodies = {
                "{\"name\":\"X Changé\",\"email\":\"user@example.com\",\"role\":\"USER\",\"password\":null}",
                "{\"name\":\"X Changé\",\"email\":\"user@example.com\",\"role\":\"USER\",\"password\":\"court7c\"}",
                "{\"name\":\"X Changé\",\"email\":\"user@example.com\",\"role\":\"USER\",\"password\":\"" + "p".repeat(73) + "\"}",
                "{\"name\":\"X Changé\",\"email\":\"user@example.com\",\"role\":\"SUPERADMIN\"}",
                "{\"name\":\"X Changé\",\"email\":\"user@example.com\"}"
        };
        for (String b : bodies) {
            MvcResult r = mvc.perform(json(withToken(put("/api/users/" + user.getId()), adminToken), b))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andReturn();
            assertNoSecrets(r, "court7c", "p".repeat(73));
        }
        User after = userRepository.findById(user.getId()).orElseThrow();
        assertThat(after.getName()).isEqualTo(before.getName());
        assertThat(after.getRole()).isEqualTo(before.getRole());
        assertThat(after.getPasswordHash()).isEqualTo(before.getPasswordHash());
    }

    // ---------- Validation (tableau X.3), création et modification ----------

    static Stream<Arguments> validCreations() {
        return Stream.of(
                Arguments.of("nom 2", "ab", "v1@example.com", "Valid-pass-1", "USER", "ab", "v1@example.com"),
                Arguments.of("nom 100", "n".repeat(100), "v2@example.com", "Valid-pass-1", "USER", "n".repeat(100), "v2@example.com"),
                Arguments.of("nom avec espaces", "  Clavier  ", "v3@example.com", "Valid-pass-1", "USER", "Clavier", "v3@example.com"),
                Arguments.of("email normalisé", "Nom", "  V4.Test@EXAMPLE.Com ", "Valid-pass-1", "USER", "Nom", "v4.test@example.com"),
                Arguments.of("email 254", "Nom", EMAIL_254, "Valid-pass-1", "USER", "Nom", EMAIL_254),
                Arguments.of("password 8", "Nom", "v6@example.com", "12345678", "USER", "Nom", "v6@example.com"),
                Arguments.of("password 72", "Nom", "v7@example.com", "x".repeat(72), "USER", "Nom", "v7@example.com"),
                Arguments.of("password avec espaces", "Nom", "v8@example.com", "  a b c d  ", "USER", "Nom", "v8@example.com"),
                Arguments.of("rôle ADMIN", "Nom", "v9@example.com", "Valid-pass-1", "ADMIN", "Nom", "v9@example.com"));
    }

    @ParameterizedTest(name = "POST valide : {0}")
    @MethodSource("validCreations")
    void createValid(String label, String name, String email, String password, String role,
                     String expectedName, String expectedEmail) throws Exception {
        String body = toJson(new java.util.LinkedHashMap<>(java.util.Map.of(
                "name", name, "email", email, "password", password, "role", role)));
        MvcResult r = mvc.perform(json(withToken(post("/api/users"), adminToken), body))
                .andExpect(status().isCreated()).andReturn();
        assertNoPasswordField(r);
        User saved = userRepository.findById(body(r).get("id").asLong()).orElseThrow();
        assertThat(saved.getName()).isEqualTo(expectedName);
        assertThat(saved.getEmail()).isEqualTo(expectedEmail);
        assertThat(saved.getRole().name()).isEqualTo(role);
        // Le mot de passe est conservé exactement (espaces compris)
        assertThat(passwordEncoder.matches(password, saved.getPasswordHash())).isTrue();
        mvc.perform(json(post("/api/auth/login"), toJson(java.util.Map.of("email", expectedEmail, "password", password))))
                .andExpect(status().isOk());
    }

    @ParameterizedTest(name = "PUT valide : {0}")
    @MethodSource("validCreations")
    void updateValid(String label, String name, String email, String password, String role,
                     String expectedName, String expectedEmail) throws Exception {
        User target = saveUser("Cible", "cible@example.com", "Cible-pass-1", Role.USER);
        String body = toJson(java.util.Map.of("name", name, "email", email, "password", password, "role", role));
        mvc.perform(json(withToken(put("/api/users/" + target.getId()), adminToken), body)).andExpect(status().isOk());
        User saved = userRepository.findById(target.getId()).orElseThrow();
        assertThat(saved.getName()).isEqualTo(expectedName);
        assertThat(saved.getEmail()).isEqualTo(expectedEmail);
        assertThat(passwordEncoder.matches(password, saved.getPasswordHash())).isTrue();
    }

    static Stream<Arguments> invalidBodies() {
        String ok = "\"password\":\"Valid-pass-1\",\"role\":\"USER\"";
        return Stream.of(
                Arguments.of("nom absent", "{\"email\":\"i@example.com\"," + ok + "}", "name"),
                Arguments.of("nom null", "{\"name\":null,\"email\":\"i@example.com\"," + ok + "}", "name"),
                Arguments.of("nom vide", "{\"name\":\"\",\"email\":\"i@example.com\"," + ok + "}", "name"),
                Arguments.of("nom espaces", "{\"name\":\"    \",\"email\":\"i@example.com\"," + ok + "}", "name"),
                Arguments.of("nom 1 après nettoyage", "{\"name\":\" a \",\"email\":\"i@example.com\"," + ok + "}", "name"),
                Arguments.of("nom 101", "{\"name\":\"" + "n".repeat(101) + "\",\"email\":\"i@example.com\"," + ok + "}", "name"),
                Arguments.of("email absent", "{\"name\":\"Nom\"," + ok + "}", "email"),
                Arguments.of("email null", "{\"name\":\"Nom\",\"email\":null," + ok + "}", "email"),
                Arguments.of("email format", "{\"name\":\"Nom\",\"email\":\"pas-un-email\"," + ok + "}", "email"),
                Arguments.of("email sans domaine", "{\"name\":\"Nom\",\"email\":\"a@b\"," + ok + "}", "email"),
                Arguments.of("email 255", "{\"name\":\"Nom\",\"email\":\"" + EMAIL_255 + "\"," + ok + "}", "email"),
                Arguments.of("password 7", "{\"name\":\"Nom\",\"email\":\"i@example.com\",\"password\":\"1234567\",\"role\":\"USER\"}", "password"),
                Arguments.of("password 73", "{\"name\":\"Nom\",\"email\":\"i@example.com\",\"password\":\"" + "x".repeat(73) + "\",\"role\":\"USER\"}", "password"),
                Arguments.of("password null", "{\"name\":\"Nom\",\"email\":\"i@example.com\",\"password\":null,\"role\":\"USER\"}", "password"),
                Arguments.of("rôle inconnu", "{\"name\":\"Nom\",\"email\":\"i@example.com\",\"password\":\"Valid-pass-1\",\"role\":\"ROOT\"}", "role"),
                Arguments.of("rôle absent", "{\"name\":\"Nom\",\"email\":\"i@example.com\",\"password\":\"Valid-pass-1\"}", "role"));
    }

    @ParameterizedTest(name = "POST invalide : {0}")
    @MethodSource("invalidBodies")
    void createInvalid(String label, String body, String field) throws Exception {
        long before = userRepository.count();
        MvcResult r = mvc.perform(json(withToken(post("/api/users"), adminToken), body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors." + field).exists())
                .andReturn();
        assertNoSecrets(r, "Valid-pass-1", "x".repeat(73));
        assertThat(userRepository.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("POST : password absent à la création => 400")
    void createWithoutPassword() throws Exception {
        long before = userRepository.count();
        mvc.perform(json(withToken(post("/api/users"), adminToken), "{\"name\":\"Nom\",\"email\":\"i@example.com\",\"role\":\"USER\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        assertThat(userRepository.count()).isEqualTo(before);
    }

    @ParameterizedTest(name = "PUT invalide : {0}")
    @MethodSource("invalidBodies")
    void updateInvalid(String label, String body, String field) throws Exception {
        User target = saveUser("Cible", "cible@example.com", "Cible-pass-1", Role.USER);
        String hash = target.getPasswordHash();
        mvc.perform(json(withToken(put("/api/users/" + target.getId()), adminToken), body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + field).exists());
        User after = userRepository.findById(target.getId()).orElseThrow();
        assertThat(after.getName()).isEqualTo("Cible");
        assertThat(after.getEmail()).isEqualTo("cible@example.com");
        assertThat(after.getRole()).isEqualTo(Role.USER);
        assertThat(after.getPasswordHash()).isEqualTo(hash);
    }
}
