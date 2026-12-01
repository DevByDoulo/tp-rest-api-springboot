package sn.isep.tprest.unit;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.security.JwtProperties;
import sn.isep.tprest.security.JwtService;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tests unitaires du JWT avec une horloge contrôlée. */
class JwtServiceTest {

    private final byte[] key = randomBytes(32);
    private final String keyBase64 = Base64.getEncoder().encodeToString(key);
    private final Instant t0 = Instant.parse("2026-12-01T10:00:00Z");

    private JwtService serviceAt(Instant instant) {
        return new JwtService(new JwtProperties(keyBase64, 900), Clock.fixed(instant, ZoneOffset.UTC));
    }

    private static User user(long id) {
        User u = new User("Awa", "awa@example.com", "$2a$10$hash", Role.USER);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    @Test
    void tokenContainsOnlySubjectIatExp() {
        String token = serviceAt(t0).generateToken(user(7));
        String header = new String(Base64.getUrlDecoder().decode(token.split("\\.")[0]), StandardCharsets.UTF_8);
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        assertThat(header).contains("\"alg\":\"HS256\"");
        assertThat(payload).contains("\"sub\":\"7\"").contains("\"iat\":" + t0.getEpochSecond())
                .contains("\"exp\":" + t0.plusSeconds(900).getEpochSecond())
                .doesNotContain("$2a$").doesNotContainIgnoringCase("password").doesNotContain("awa@example.com");
        assertThat(serviceAt(t0.plusSeconds(899)).extractUserId(token)).isEqualTo(7L);
    }

    @Test
    void expiredTokenIsRejected() {
        String token = serviceAt(t0).generateToken(user(7));
        assertThatThrownBy(() -> serviceAt(t0.plusSeconds(901)).extractUserId(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void unsignedTamperedAndForeignTokensAreRejected() {
        JwtService service = serviceAt(t0);
        String unsigned = Jwts.builder().subject("7").issuedAt(Date.from(t0))
                .expiration(Date.from(t0.plusSeconds(60))).compact();
        assertThatThrownBy(() -> service.extractUserId(unsigned)).isInstanceOf(JwtException.class);

        String valid = service.generateToken(user(7));
        String[] parts = valid.split("\\.");
        String forged = Base64.getUrlEncoder().withoutPadding().encodeToString(
                ("{\"sub\":\"1\",\"iat\":" + t0.getEpochSecond() + ",\"exp\":" + t0.plusSeconds(60).getEpochSecond() + "}")
                        .getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> service.extractUserId(parts[0] + "." + forged + "." + parts[2]))
                .isInstanceOf(JwtException.class);

        String foreign = Jwts.builder().subject("7").issuedAt(Date.from(t0)).expiration(Date.from(t0.plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(randomBytes(32)), Jwts.SIG.HS256).compact();
        assertThatThrownBy(() -> service.extractUserId(foreign)).isInstanceOf(JwtException.class);

        assertThatThrownBy(() -> service.extractUserId("pas.un.jwt")).isInstanceOf(JwtException.class);
    }

    @Test
    void otherHmacAlgorithmIsRejectedEvenWithSameKey() {
        byte[] longKey = randomBytes(64);
        JwtService service = new JwtService(
                new JwtProperties(Base64.getEncoder().encodeToString(longKey), 900), Clock.fixed(t0, ZoneOffset.UTC));
        String hs512 = Jwts.builder().subject("7").issuedAt(Date.from(t0)).expiration(Date.from(t0.plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(longKey), Jwts.SIG.HS512).compact();
        assertThatThrownBy(() -> service.extractUserId(hs512)).isInstanceOf(JwtException.class);
    }

    @Test
    void shortOrInvalidKeyPreventsStartup() {
        String shortKey = Base64.getEncoder().encodeToString(randomBytes(31));
        assertThatThrownBy(() -> new JwtService(new JwtProperties(shortKey, 900), Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("32 octets");
        assertThatThrownBy(() -> new JwtService(new JwtProperties("ceci n'est pas du base64 !", 900), Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class);
    }

    private static byte[] randomBytes(int n) {
        byte[] b = new byte[n];
        new SecureRandom().nextBytes(b);
        return b;
    }
}
