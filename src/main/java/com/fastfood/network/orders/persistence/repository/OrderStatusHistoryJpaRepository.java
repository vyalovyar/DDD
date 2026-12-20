package com.fastfood.network.orders.persistence.repository;

import com.fastfood.network.orders.persistence.entity.OrderStatusHistoryEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderStatusHistoryJpaRepository extends JpaRepository<OrderStatusHistoryEntity, UUID> {
    List<OrderStatusHistoryEntity> findAllByOrder_IdOrderByChangedAtAsc(UUID orderId);
}
