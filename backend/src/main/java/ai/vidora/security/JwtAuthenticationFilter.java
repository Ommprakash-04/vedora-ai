package ai.vidora.security;

import ai.vidora.domain.Enums;
import ai.vidora.domain.Profile;
import ai.vidora.exception.ApiException;
import ai.vidora.exception.ErrorResponse;
import ai.vidora.service.ProfileService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final SupabaseJwtVerifier jwtVerifier;
    private final ProfileService profileService;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(
            SupabaseJwtVerifier jwtVerifier,
            ProfileService profileService,
            ObjectMapper objectMapper
    ) {
        this.jwtVerifier = jwtVerifier;
        this.profileService = profileService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String token = extractToken(request);
        if (token == null) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            SupabaseJwtVerifier.VerifiedClaims claims = jwtVerifier.verify(token);
            Profile profile = profileService.getOrProvisionProfile(claims);
            if (profile.getStatus() == Enums.UserStatus.SUSPENDED) {
                writeUnauthorized(response, HttpStatus.FORBIDDEN, "ACCOUNT_SUSPENDED", "Your account has been suspended.");
                return;
            }

            AuthenticatedUser principal = new AuthenticatedUser(
                    profile.getId(),
                    profile.getEmail(),
                    profile.getRole(),
                    profile.isEmailVerified()
            );
            MDC.put("userId", profile.getId().toString());

            var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + profile.getRole().name()));
            var auth = new UsernamePasswordAuthenticationToken(principal, null, authorities);
            SecurityContextHolder.getContext().setAuthentication(auth);
            filterChain.doFilter(request, response);
        } catch (ApiException ex) {
            SecurityContextHolder.clearContext();
            writeUnauthorized(response, ex.getStatus(), ex.getCode(), ex.getMessage());
        }
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            String value = header.substring(7).trim();
            if (!value.isEmpty()) {
                return value;
            }
        }
        // Native browser EventSource for SSE cannot send Authorization headers; accept query token strictly on stream endpoints
        String uri = request.getRequestURI();
        if (uri != null && uri.startsWith("/api/jobs/") && uri.endsWith("/stream")) {
            String queryToken = request.getParameter("token");
            if (queryToken != null && !queryToken.isBlank()) {
                return queryToken.trim();
            }
        }
        return null;
    }

    private void writeUnauthorized(HttpServletResponse response, HttpStatus status, String code, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), ErrorResponse.of(code, message, MDC.get("requestId")));
    }
}
