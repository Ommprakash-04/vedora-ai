package ai.vidora.repository;

import ai.vidora.domain.UserQuota;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;

public interface UserQuotaRepository extends JpaRepository<UserQuota, UUID> {
    @Query("SELECT COALESCE(SUM(q.usedStorageBytes), 0) FROM UserQuota q")
    long sumAllUsedStorageBytes();
}
