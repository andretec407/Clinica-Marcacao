package br.com.nassautickets.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Date;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtService {
    private static final Duration VALIDITY = Duration.ofHours(8);
    private final SecretKey key;

    public JwtService(@Value("${nassau.jwt-secret:}") String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("Defina JWT_SECRET (no .env ou nas variáveis de ambiente) antes de iniciar o back-end.");
        }
        this.key = new SecretKeySpec(sha256(secret), "HmacSHA256");
    }

    public String sign(String id, String name, String email, String role) {
        Date now = new Date();
        return Jwts.builder()
                .subject(id)
                .claim("name", name)
                .claim("email", email)
                .claim("role", role)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + VALIDITY.toMillis()))
                .signWith(key)
                .compact();
    }

    /** Lança JwtException (ou IllegalArgumentException) se o token for inválido ou estiver vencido. */
    public AuthUser verify(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        String role = claims.get("role", String.class);
        if (claims.getSubject() == null || role == null) {
            throw new JwtException("Token sem dados do usuário.");
        }
        return new AuthUser(claims.getSubject(), claims.get("name", String.class), claims.get("email", String.class), role);
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
