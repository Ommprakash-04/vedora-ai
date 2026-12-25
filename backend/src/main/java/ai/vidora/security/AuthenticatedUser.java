package ai.vidora.security;

import ai.vidora.domain.Enums;

import java.security.Principal;
import java.util.UUID;

public record AuthenticatedUser(
        UUID id,
        String email,
        Enums.UserRole role,
        boolean emailVerified
) implements Principal {
    @Override
    public String getName() {
        return id.toString();
    }

    public boolean isAdmin() {
        return role == Enums.UserRole.ADMIN;
    }
}
