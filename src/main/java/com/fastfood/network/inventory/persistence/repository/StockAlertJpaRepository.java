package com.fastfood.network.inventory.persistence.repository;

import com.fastfood.network.inventory.persistence.entity.StockAlertEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockAlertJpaRepository extends JpaRepository<StockAlertEntity, UUID> {
    boolean existsByProductIdAndResolvedAtIsNull(UUID productId);
    List<StockAlertEntity> findAllByResolvedAtIsNullOrderByCreatedAtAsc();
    @Query(value = "update inventory.stock_alerts set resolved_at = now() where product_id = :productId and resolved_at is null", nativeQuery = true)
    @org.springframework.data.jpa.repository.Modifying
    int resolveActive(@Param("productId") UUID productId);
}
