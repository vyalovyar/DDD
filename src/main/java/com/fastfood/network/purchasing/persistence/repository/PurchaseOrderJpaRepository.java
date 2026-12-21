package com.fastfood.network.purchasing.persistence.repository;

import com.fastfood.network.purchasing.persistence.entity.PurchaseOrderEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PurchaseOrderJpaRepository extends JpaRepository<PurchaseOrderEntity, UUID> {
    Page<PurchaseOrderEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PurchaseOrderEntity p where p.id = :id")
    Optional<PurchaseOrderEntity> findByIdForUpdate(@Param("id") UUID id);
}
