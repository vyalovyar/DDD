package com.fastfood.network.orders.persistence.repository;

import com.fastfood.network.orders.persistence.entity.OrderLineEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderLineJpaRepository extends JpaRepository<OrderLineEntity, UUID> {
    List<OrderLineEntity> findAllByOrder_IdOrderByIdAsc(UUID orderId);
    Optional<OrderLineEntity> findByIdAndOrder_Id(UUID lineId, UUID orderId);
    long deleteByIdAndOrder_Id(UUID lineId, UUID orderId);
}
