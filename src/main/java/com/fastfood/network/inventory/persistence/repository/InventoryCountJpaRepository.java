package com.fastfood.network.inventory.persistence.repository;

import com.fastfood.network.inventory.persistence.entity.InventoryCountEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryCountJpaRepository extends JpaRepository<InventoryCountEntity, UUID> {
}
