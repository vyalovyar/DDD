package com.fastfood.network.purchasing.persistence.repository;

import com.fastfood.network.purchasing.persistence.entity.SupplierEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupplierJpaRepository extends JpaRepository<SupplierEntity, UUID> {
    List<SupplierEntity> findAllByActiveTrueOrderByNameAsc();
    boolean existsByIdAndActiveTrue(UUID id);
}
