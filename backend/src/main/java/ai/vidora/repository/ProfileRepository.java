package ai.vidora.repository;

import ai.vidora.domain.Enums;
import ai.vidora.domain.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface ProfileRepository extends JpaRepository<Profile, UUID> {
    Optional<Profile> findByEmailIgnoreCase(String email);
    long countByStatus(Enums.UserStatus status);
    long countByLastActiveAtAfter(Instant cutoff);
    Page<Profile> findByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCase(String email, String fullName, Pageable pageable);
}
