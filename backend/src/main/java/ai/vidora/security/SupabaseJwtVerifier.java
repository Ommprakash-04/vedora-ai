package ai.vidora.security;

import ai.vidora.config.VidoraProperties;
import ai.vidora.exception.ApiException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Component
public class SupabaseJwtVerifier {

    public record VerifiedClaims(UUID userId, String email, boolean emailVerified, String fullName) {}

    private final VidoraProperties properties;
    private final AtomicReference<JwtDecoder> jwksDecoderRef = new AtomicReference<>();

    public SupabaseJwtVerifier(VidoraProperties properties) {
        this.properties = properties;
    }

    public VerifiedClaims verify(String token) {
        if (token == null || token.isBlank()) {
            throw ApiException.unauthorized("Missing authentication token.");
        }

        String secret = properties.getSupabase().getJwtSecret();
        if (secret != null && secret.length() >= 32) {
            try {
                return verifyWithHs256(token, secret);
            } catch (JwtException | IllegalArgumentException ex) {
                // Fall back to JWKS if Supabase project uses asymmetric keys (ES256/RS256)
                log.debug("HS256 verification did not match token, checking JWKS if configured: {}", ex.getMessage());
            }
        }

        String supabaseUrl = properties.getSupabase().getUrl();
        if (supabaseUrl != null && !supabaseUrl.isBlank()) {
            return verifyWithJwks(token, supabaseUrl);
        }

        throw ApiException.unauthorized("Invalid or expired authentication token.");
    }

    private VerifiedClaims verifyWithHs256(String token, String secret) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        String sub = claims.getSubject();
        if (sub == null || sub.isBlank()) {
            throw ApiException.unauthorized("JWT subject is missing.");
        }

        UUID userId = UUID.fromString(sub);
        String email = claims.get("email", String.class);
        boolean emailVerified = isEmailVerified(claims.get("email_verified"), claims.get("user_metadata"));
        String fullName = extractFullName(claims.get("user_metadata"));
        return new VerifiedClaims(userId, email != null ? email : userId + "@vidora.local", emailVerified, fullName);
    }

    private VerifiedClaims verifyWithJwks(String token, String supabaseUrl) {
        try {
            JwtDecoder decoder = getOrCreateJwksDecoder(supabaseUrl);
            Jwt jwt = decoder.decode(token);
            String sub = jwt.getSubject();
            if (sub == null || sub.isBlank()) {
                throw ApiException.unauthorized("JWT subject is missing.");
            }
            UUID userId = UUID.fromString(sub);
            String email = jwt.getClaimAsString("email");
            Object userMeta = jwt.getClaim("user_metadata");
            boolean emailVerified = isEmailVerified(jwt.getClaim("email_verified"), userMeta);
            String fullName = extractFullName(userMeta);
            return new VerifiedClaims(userId, email != null ? email : userId + "@vidora.local", emailVerified, fullName);
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw ApiException.unauthorized("Invalid or expired authentication token.");
        }
    }

    private JwtDecoder getOrCreateJwksDecoder(String supabaseUrl) {
        JwtDecoder existing = jwksDecoderRef.get();
        if (existing != null) {
            return existing;
        }
        String cleanBase = supabaseUrl.endsWith("/") ? supabaseUrl.substring(0, supabaseUrl.length() - 1) : supabaseUrl;
        String jwkSetUri = cleanBase + "/auth/v1/.well-known/jwks.json";
        JwtDecoder created = NimbusJwtDecoder.withJwkSetUri(jwkSetUri)
                .jwsAlgorithms(algs -> {
                    algs.add(SignatureAlgorithm.ES256);
                    algs.add(SignatureAlgorithm.RS256);
                })
                .build();
        jwksDecoderRef.compareAndSet(null, created);
        return jwksDecoderRef.get();
    }

    private boolean isEmailVerified(Object emailVerifiedClaim, Object userMetaObj) {
        if (emailVerifiedClaim instanceof Boolean b) {
            return b;
        }
        if (userMetaObj instanceof Map<?, ?> map && map.get("email_verified") instanceof Boolean b) {
            return b;
        }
        return false;
    }

    private String extractFullName(Object userMetaObj) {
        if (userMetaObj instanceof Map<?, ?> map && map.get("full_name") instanceof String s) {
            return s;
        }
        return null;
    }
}
