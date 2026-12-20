package com.fastfood.network.orders.persistence.repository;

import com.fastfood.network.orders.persistence.entity.MenuItemEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MenuItemJpaRepository extends JpaRepository<MenuItemEntity, UUID> {
    List<MenuItemEntity> findAllByActiveTrueOrderByNameAsc();
    Optional<MenuItemEntity> findByIdAndActiveTrue(UUID id);
}
