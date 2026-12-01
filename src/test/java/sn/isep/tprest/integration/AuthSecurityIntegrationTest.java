package sn.isep.tprest.integration;

import com.fasterxml.jackson.databind.JsonNode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;
import sn.isep.tprest.AbstractIntegrationTest;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Inscription, connexion, JWT, rôles, sessions et accès à la documentation (sécurité réelle). */
class AuthSecurityIntegrationTest extends AbstractIntegrationTest {

    // ---------- Inscription ----------

    @Test
    @DisplayName("Inscription publique : 201, rôle USER, Location, email normalisé, sans mot de passe")
    void registerCreatesUserRole() throws Exception {
        MvcResult result = mvc.perform(json(post("/api/auth/register"),
                        "{\"name\":\"  Awa Diop  \",\"email\":\"  Awa.Diop@Example.COM \",\"password\":\"Secret-123\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, org.hamcrest.Matchers.matchesPattern(".*/api/users/\\d+$")))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.name").value("Awa Diop"))
                .andExpect(jsonPath("$.email").value("awa.diop@example.com"))
                .andReturn();
        assertNoPasswordField(result);
        assertNoSecrets(result, "Secret-123");
        User saved = userRepository.findByEmail("awa.diop@example.com").orElseThrow();
        assertThat(saved.getRole()).isEqualTo(Role.USER);
        assertThat(saved.getPasswordHash()).startsWith("$2").isNotEqualTo("Secret-123");
        assertThat(passwordEncoder.matches("Secret-123", saved.getPasswordHash())).isTrue();
    }

    @Test
    @DisplayName("Inscription avec role : 400 et aucune création")
    void registerWithRoleIsRejected() throws Exception {
        long before = userRepository.count();
        mvc.perform(json(post("/api/auth/register"),
                        "{\"name\":\"Pirate\",\"email\":\"pirate@example.com\",\"password\":\"Secret-123\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.role").exists());
        mvc.perform(json(post("/api/auth/register"),
                        "{\"name\":\"Pirate\",\"email\":\"pirate@example.com\",\"password\":\"Secret-123\",\"role\":\"USER\"}"))
                .andExpect(status().isBadRequest());
        assertThat(userRepository.count()).isEqualTo(before);
        assertThat(userRepository.existsByEmail("pirate@example.com")).isFalse();
    }

    @Test
    @DisplayName("Inscription avec un email existant après normalisation : 409")
    void registerDuplicateEmailAfterNormalization() throws Exception {
        long before = userRepository.count();
        mvc.perform(json(post("/api/auth/register"),
                        "{\"name\":\"Copie\",\"email\":\"  USER@example.com \",\"password\":\"Secret-123\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errors.email").exists());
        assertThat(userRepository.count()).isEqualTo(before);
    }

    // ---------- Connexion ----------

    @Test
    @DisplayName("Connexion réussie : JWT HS256 avec sub=id, iat, exp (900 s), sans secret")
    void loginSuccess() throws Exception {
        MvcResult result = mvc.perform(json(post("/api/auth/login"),
                        "{\"email\":\"  USER@Example.com \",\"password\":\"" + USER_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.accessToken").isString())
                .andReturn();
        assertNoPasswordField(result);
        String token = body(result).get("accessToken").asText();

        String headerJson = new String(Base64.getUrlDecoder().decode(token.split("\\.")[0]), StandardCharsets.UTF_8);
        assertThat(headerJson).contains("\"alg\":\"HS256\"");
        Claims claims = Jwts.parser().verifyWith(Keys.hmacShaKeyFor(TEST_KEY)).build()
                .parseSignedClaims(token).getPayload();
        assertThat(claims.getSubject()).isEqualTo(String.valueOf(user.getId()));
        assertThat(claims.getIssuedAt()).isNotNull();
        assertThat(claims.getExpiration().getTime() - claims.getIssuedAt().getTime()).isEqualTo(900_000L);
        String payloadJson = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        assertThat(payloadJson).doesNotContainIgnoringCase("password").doesNotContain("$2a$");

        mvc.perform(withToken(get("/api/products"), token)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Email inconnu et mauvais mot de passe : même message générique en 401")
    void loginFailuresAreGeneric() throws Exception {
        MvcResult unknown = mvc.perform(json(post("/api/auth/login"),
                        "{\"email\":\"inconnu@example.com\",\"password\":\"" + USER_PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized()).andReturn();
        MvcResult wrong = mvc.perform(json(post("/api/auth/login"),
                        "{\"email\":\"user@example.com\",\"password\":\"Mauvais-pass-1\"}"))
                .andExpect(status().isUnauthorized()).andReturn();
        assertThat(body(unknown).get("message").asText()).isEqualTo(body(wrong).get("message").asText());
        assertThat(body(unknown).get("status").asInt()).isEqualTo(401);
        assertNoSecrets(wrong, "Mauvais-pass-1");
    }

    @Test
    @DisplayName("Le mot de passe est comparé sans modification (espaces significatifs)")
    void loginPasswordNotTrimmed() throws Exception {
        saveUser("Espace", "espace@example.com", "  avec espaces  ", Role.USER);
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"espace@example.com\",\"password\":\"avec espaces\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"espace@example.com\",\"password\":\"  avec espaces  \"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Connexion avec un corps mal formé : 400")
    void loginMalformedBody() throws Exception {
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"user@example.com\",\"password\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"user@example.com\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    // ---------- Tokens ----------

    @Test
    @DisplayName("Token absent : 401 JSON")
    void missingToken() throws Exception {
        mvc.perform(get("/api/products"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, org.hamcrest.Matchers.containsString("application/json")))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").isString());
    }

    @Test
    @DisplayName("Token altéré, non signé, expiré, signé avec une autre clé ou mal formé : 401 JSON")
    void invalidTokens() throws Exception {
        String valid = adminToken;
        String[] parts = valid.split("\\.");
        // Altération du payload : on remplace le sujet
        String forgedPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                ("{\"sub\":\"" + user.getId() + "\",\"iat\":" + Instant.now().getEpochSecond()
                        + ",\"exp\":" + Instant.now().plusSeconds(600).getEpochSecond() + "}").getBytes(StandardCharsets.UTF_8));
        String tampered = parts[0] + "." + forgedPayload + "." + parts[2];
        String badSignature = parts[0] + "." + parts[1] + "." + parts[2].substring(0, parts[2].length() - 4) + "AAAA";

        String unsigned = Jwts.builder().subject(String.valueOf(admin.getId()))
                .issuedAt(new Date()).expiration(Date.from(Instant.now().plusSeconds(600))).compact();

        String expired = Jwts.builder().subject(String.valueOf(admin.getId()))
                .issuedAt(Date.from(Instant.now().minusSeconds(2000)))
                .expiration(Date.from(Instant.now().minusSeconds(1000)))
                .signWith(Keys.hmacShaKeyFor(TEST_KEY), Jwts.SIG.HS256).compact();

        byte[] otherKey = new byte[32];
        new SecureRandom().nextBytes(otherKey);
        String otherKeyToken = Jwts.builder().subject(String.valueOf(admin.getId()))
                .issuedAt(new Date()).expiration(Date.from(Instant.now().plusSeconds(600)))
                .signWith(Keys.hmacShaKeyFor(otherKey), Jwts.SIG.HS256).compact();

        for (String token : new String[]{tampered, badSignature, unsigned, expired, otherKeyToken, "abc.def.ghi", "n'importe quoi"}) {
            MvcResult result = mvc.perform(withToken(get("/api/products"), token))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401))
                    .andReturn();
            assertNoSecrets(result, token);
        }
        // Schéma d'en-tête différent de Bearer
        mvc.perform(get("/api/products").header(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz"))
                .andExpect(status().isUnauthorized());
        // Double préfixe "Bearer Bearer <token>"
        mvc.perform(get("/api/products").header(HttpHeaders.AUTHORIZATION, "Bearer Bearer " + valid))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Token sans claim exp : refusé")
    void tokenWithoutExpirationIsRejected() throws Exception {
        String noExp = Jwts.builder().subject(String.valueOf(admin.getId())).issuedAt(new Date())
                .signWith(Keys.hmacShaKeyFor(TEST_KEY), Jwts.SIG.HS256).compact();
        mvc.perform(withToken(get("/api/products"), noExp)).andExpect(status().isUnauthorized());
    }

    // ---------- Rôles ----------

    @Test
    @DisplayName("USER et ADMIN sur les mêmes routes : 403 pour USER sur les routes ADMIN")
    void compareUserAndAdminAccess() throws Exception {
        String product = "{\"name\":\"Souris\",\"price\":10.50}";
        mvc.perform(withToken(get("/api/products"), userToken)).andExpect(status().isOk());
        mvc.perform(withToken(get("/api/products"), adminToken)).andExpect(status().isOk());

        mvc.perform(json(withToken(post("/api/products"), userToken), product))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        mvc.perform(json(withToken(post("/api/products"), adminToken), product)).andExpect(status().isCreated());

        mvc.perform(withToken(get("/api/users"), userToken)).andExpect(status().isForbidden());
        mvc.perform(withToken(get("/api/users"), adminToken)).andExpect(status().isOk());

        // Même pour consulter son propre compte, /api/users est réservé à ADMIN
        mvc.perform(withToken(get("/api/users/" + user.getId()), userToken)).andExpect(status().isForbidden());
        mvc.perform(json(withToken(put("/api/users/" + user.getId()), userToken),
                        "{\"name\":\"User Test\",\"email\":\"user@example.com\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(withToken(delete("/api/users/" + admin.getId()), userToken)).andExpect(status().isForbidden());
        assertThat(userRepository.findById(user.getId()).orElseThrow().getRole()).isEqualTo(Role.USER);
    }

    @Test
    @DisplayName("Compte supprimé : son token encore valide reçoit 401")
    void deletedAccountGets401() throws Exception {
        User temp = saveUser("Temporaire", "temp@example.com", "Temp-pass-123", Role.ADMIN);
        String token = jwtService.generateToken(temp);
        mvc.perform(withToken(get("/api/users"), token)).andExpect(status().isOk());
        mvc.perform(withToken(delete("/api/users/" + temp.getId()), adminToken)).andExpect(status().isNoContent());
        mvc.perform(withToken(get("/api/products"), token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("Changement de rôle avec un token déjà émis : appliqué dès la requête suivante")
    void roleChangeAppliesImmediately() throws Exception {
        User second = saveUser("Second Admin", "second@example.com", "Second-pass-1", Role.ADMIN);
        String token = jwtService.generateToken(second);
        mvc.perform(withToken(get("/api/users"), token)).andExpect(status().isOk());

        mvc.perform(json(withToken(put("/api/users/" + second.getId()), adminToken),
                        "{\"name\":\"Second Admin\",\"email\":\"second@example.com\",\"role\":\"USER\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("USER"));
        mvc.perform(withToken(get("/api/users"), token)).andExpect(status().isForbidden());
        mvc.perform(withToken(get("/api/products"), token)).andExpect(status().isOk());

        // Promotion d'un USER : son token existant obtient les droits ADMIN
        mvc.perform(json(withToken(put("/api/users/" + user.getId()), adminToken),
                        "{\"name\":\"User Test\",\"email\":\"user@example.com\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk());
        mvc.perform(withToken(get("/api/users"), userToken)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Changement de mot de passe : connexion avec la nouvelle valeur, refus de l'ancienne")
    void passwordChange() throws Exception {
        mvc.perform(json(withToken(put("/api/users/" + user.getId()), adminToken),
                        "{\"name\":\"User Test\",\"email\":\"user@example.com\",\"role\":\"USER\",\"password\":\"Nouveau-pass-99\"}"))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"user@example.com\",\"password\":\"Nouveau-pass-99\"}"))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"user@example.com\",\"password\":\"" + USER_PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- Sessions et documentation ----------

    @Test
    @DisplayName("Aucune session serveur ni cookie d'authentification")
    void noSession() throws Exception {
        MvcResult login = mvc.perform(json(post("/api/auth/login"),
                "{\"email\":\"admin@example.com\",\"password\":\"" + ADMIN_PASSWORD + "\"}")).andReturn();
        MvcResult call = mvc.perform(withToken(get("/api/users"), adminToken)).andExpect(status().isOk()).andReturn();
        for (MvcResult result : new MvcResult[]{login, call}) {
            assertThat(result.getRequest().getSession(false)).isNull();
            assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE)).isNull();
            assertThat(result.getResponse().getCookies()).isEmpty();
        }
        // Une seconde requête sans token n'est pas authentifiée par un état serveur
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Documentation accessible sans token ; bearerAuth déclaré ; inscription/connexion publiques")
    void documentationIsPublic() throws Exception {
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs.yaml")).andExpect(status().isOk());
        MvcResult docs = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn();
        JsonNode api = body(docs);

        JsonNode scheme = api.at("/components/securitySchemes/bearerAuth");
        assertThat(scheme.get("type").asText()).isEqualTo("http");
        assertThat(scheme.get("scheme").asText()).isEqualTo("bearer");
        assertThat(scheme.get("bearerFormat").asText()).isEqualTo("JWT");

        // Opérations publiques : aucune exigence de sécurité (absente ou liste vide)
        assertThat(api.at("/paths/~1api~1auth~1register/post").isObject()).isTrue();
        assertThat(api.at("/paths/~1api~1auth~1register/post/security")).isEmpty();
        assertThat(api.at("/paths/~1api~1auth~1login/post/security")).isEmpty();
        for (String pointer : new String[]{"/paths/~1api~1products/get", "/paths/~1api~1products/post",
                "/paths/~1api~1products~1{id}/put", "/paths/~1api~1products~1{id}/delete",
                "/paths/~1api~1users/get", "/paths/~1api~1users/post", "/paths/~1api~1users~1{id}/get",
                "/paths/~1api~1users~1{id}/put", "/paths/~1api~1users~1{id}/delete", "/paths/~1api~1products~1{id}/get"}) {
            assertThat(api.at(pointer + "/security/0/bearerAuth").isArray()).as(pointer).isTrue();
        }
        // Les modèles de réponse ne contiennent pas de mot de passe
        assertThat(api.at("/components/schemas/UserResponse/properties").has("password")).isFalse();
        assertThat(api.at("/components/schemas/LoginResponse/properties").has("password")).isFalse();
        // La documentation n'ouvre pas les routes métier
        mvc.perform(get("/api/products")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Route inconnue sans token : 401 JSON (jamais de page HTML)")
    void unknownRouteWithoutToken() throws Exception {
        mvc.perform(get("/api/inconnu")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        mvc.perform(withToken(get("/api/inconnu"), adminToken)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
