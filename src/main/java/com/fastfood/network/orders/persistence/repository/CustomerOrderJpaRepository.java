package com.fastfood.network.orders.persistence.repository;

import com.fastfood.network.orders.domain.OrderStatus;
import com.fastfood.network.orders.persistence.entity.CustomerOrderEntity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerOrderJpaRepository extends JpaRepository<CustomerOrderEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrderEntity o where o.id = :id")
    Optional<CustomerOrderEntity> findByIdForUpdate(@Param("id") UUID id);

    List<CustomerOrderEntity> findAllByOrderByCreatedAtDesc();
    Page<CustomerOrderEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
    List<CustomerOrderEntity> findAllByStatusInOrderByCreatedAtAsc(List<OrderStatus> statuses);
}
