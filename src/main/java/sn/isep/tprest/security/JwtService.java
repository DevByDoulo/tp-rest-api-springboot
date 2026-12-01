package sn.isep.tprest.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;
import sn.isep.tprest.entity.User;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

/**
 * Émission et vérification des JWT HS256.
 * Le token contient uniquement : sub (id stable de l'utilisateur), iat et exp. Jamais de mot de passe ni de hachage.
 */
@Service
public class JwtService {

    public static final String ALGORITHM = "HS256";
    public static final int MIN_KEY_BYTES = 32;

    private final SecretKey key;
    private final long ttlSeconds;
    private final Clock clock;

    public JwtService(JwtProperties properties, Clock clock) {
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(properties.secretBase64().strip());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("JWT_SECRET_BASE64 n'est pas une valeur Base64 valide");
        }
        if (keyBytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("JWT_SECRET_BASE64 doit contenir au moins " + MIN_KEY_BYTES
                    + " octets après décodage (actuellement " + keyBytes.length + ")");
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.ttlSeconds = properties.ttlSeconds();
        this.clock = clock;
    }

    public String generateToken(User user) {
        Instant now = clock.instant();
        return Jwts.builder()
                .header().add("typ", "JWT").and()
                .subject(String.valueOf(user.getId()))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttlSeconds)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * Vérifie la signature, l'algorithme (HS256 uniquement) et l'expiration, puis renvoie l'id (sujet).
     * Les tokens non signés (alg=none), modifiés, mal formés ou expirés lèvent une JwtException.
     */
    public Long extractUserId(String token) {
        Jws<Claims> jws = Jwts.parser()
                .verifyWith(key)
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(token);
        if (!ALGORITHM.equals(jws.getHeader().getAlgorithm())) {
            throw new JwtException("Algorithme JWT inattendu");
        }
        Claims claims = jws.getPayload();
        if (claims.getExpiration() == null || claims.getIssuedAt() == null || claims.getSubject() == null) {
            throw new JwtException("Claims JWT obligatoires manquants");
        }
        try {
            return Long.valueOf(claims.getSubject());
        } catch (NumberFormatException ex) {
            throw new JwtException("Sujet JWT invalide");
        }
    }

    public long getTtlSeconds() {
        return ttlSeconds;
    }
}
