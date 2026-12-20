package com.fastfood.network.purchasing.persistence.repository;

import com.fastfood.network.purchasing.persistence.entity.PurchaseOrderLineEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchaseOrderLineJpaRepository extends JpaRepository<PurchaseOrderLineEntity, UUID> {
    List<PurchaseOrderLineEntity> findAllByPurchaseOrder_Id(UUID purchaseOrderId);
    Optional<PurchaseOrderLineEntity> findByPurchaseOrder_IdAndProduct_Id(UUID purchaseOrderId, UUID productId);
    long deleteByPurchaseOrder_IdAndProduct_Id(UUID purchaseOrderId, UUID productId);
}
