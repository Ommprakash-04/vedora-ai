package ai.vidora.repository;

import ai.vidora.domain.Enums;
import ai.vidora.domain.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID> {
    Optional<Project> findByIdAndUserId(UUID id, UUID userId);
    Page<Project> findByUserId(UUID userId, Pageable pageable);
    Page<Project> findByUserIdAndTitleContainingIgnoreCase(UUID userId, String title, Pageable pageable);
    Page<Project> findByUserIdAndProjectType(UUID userId, Enums.ProjectType projectType, Pageable pageable);
    Page<Project> findByUserIdAndLatestStatus(UUID userId, Enums.ProjectStatus latestStatus, Pageable pageable);
    Page<Project> findByUserIdAndProjectTypeAndLatestStatus(UUID userId, Enums.ProjectType projectType, Enums.ProjectStatus latestStatus, Pageable pageable);
    long countByUserId(UUID userId);
}
