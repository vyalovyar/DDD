package com.fastfood.network.purchasing.persistence.repository;

import com.fastfood.network.purchasing.persistence.entity.DeliveryLineEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryLineJpaRepository extends JpaRepository<DeliveryLineEntity, UUID> {
    List<DeliveryLineEntity> findAllByDelivery_Id(UUID deliveryId);
}
