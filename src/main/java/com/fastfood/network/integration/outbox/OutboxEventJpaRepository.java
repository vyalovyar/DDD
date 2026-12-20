package com.fastfood.network.integration.outbox;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxEventJpaRepository extends JpaRepository<OutboxEventEntity, UUID> {

    long countByProcessedAtIsNull();
    long countByProcessedAtIsNotNull();
    long countByProcessedAtIsNullAndAttemptsGreaterThan(int attempts);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from OutboxEventEntity e where e.processedAt is null and e.availableAt <= :now order by e.occurredAt asc")
    List<OutboxEventEntity> findPendingForUpdate(@Param("now") Instant now, Pageable pageable);
}
