package ai.vidora.repository;

import ai.vidora.domain.Enums;
import ai.vidora.domain.UsageRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.UUID;

public interface UsageRecordRepository extends JpaRepository<UsageRecord, UUID> {

    @Query("""
            SELECT COALESCE(SUM(u.units), 0)
            FROM UsageRecord u
            WHERE u.userId = :userId AND u.usageDate = :date AND u.usageType = :usageType
            """)
    long sumUnitsForUserAndDateAndType(
            @Param("userId") UUID userId,
            @Param("date") LocalDate date,
            @Param("usageType") Enums.UsageType usageType
    );

    Page<UsageRecord> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);
}
