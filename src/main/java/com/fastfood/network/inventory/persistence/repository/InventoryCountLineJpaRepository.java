package com.fastfood.network.inventory.persistence.repository;

import com.fastfood.network.inventory.persistence.entity.InventoryCountLineEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryCountLineJpaRepository extends JpaRepository<InventoryCountLineEntity, UUID> {
    List<InventoryCountLineEntity> findAllByInventoryCount_Id(UUID countId);
    Optional<InventoryCountLineEntity> findByIdAndInventoryCount_Id(UUID lineId, UUID countId);
}
