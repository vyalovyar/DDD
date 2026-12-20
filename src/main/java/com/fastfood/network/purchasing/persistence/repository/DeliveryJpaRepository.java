package com.fastfood.network.purchasing.persistence.repository;

import com.fastfood.network.purchasing.persistence.entity.DeliveryEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryJpaRepository extends JpaRepository<DeliveryEntity, UUID> {
    Optional<DeliveryEntity> findByPurchaseOrder_Id(UUID purchaseOrderId);
}
