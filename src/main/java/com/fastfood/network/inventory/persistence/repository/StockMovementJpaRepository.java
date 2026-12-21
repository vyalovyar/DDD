package com.fastfood.network.inventory.persistence.repository;

import com.fastfood.network.inventory.persistence.entity.StockMovementEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockMovementJpaRepository extends JpaRepository<StockMovementEntity, UUID> {
    List<StockMovementEntity> findTop100ByOrderByOccurredAtDesc();
    List<StockMovementEntity> findTop100ByBatch_Product_IdOrderByOccurredAtDesc(UUID productId);
    Page<StockMovementEntity> findAllByOrderByOccurredAtDesc(Pageable pageable);
    Page<StockMovementEntity> findAllByBatch_Product_IdOrderByOccurredAtDesc(UUID productId, Pageable pageable);
}
