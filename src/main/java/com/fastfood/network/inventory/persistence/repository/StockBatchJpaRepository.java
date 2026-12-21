package com.fastfood.network.inventory.persistence.repository;

import com.fastfood.network.inventory.persistence.entity.StockBatchEntity;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockBatchJpaRepository extends JpaRepository<StockBatchEntity, UUID> {
    boolean existsBySourceDeliveryLine_Id(UUID deliveryLineId);

    List<StockBatchEntity> findAllByProduct_IdAndRemainingQuantityGreaterThanOrderByExpirationDateAscReceivedAtAsc(
            UUID productId, BigDecimal quantity);

    List<StockBatchEntity> findAllByRemainingQuantityGreaterThanOrderByExpirationDateAscReceivedAtAsc(BigDecimal quantity);

    List<StockBatchEntity> findAllByProduct_IdOrderByExpirationDateAscReceivedAtAsc(UUID productId);

    Page<StockBatchEntity> findAllByProduct_IdOrderByExpirationDateAscReceivedAtAsc(
            UUID productId, Pageable pageable);

    List<StockBatchEntity> findAllByExpirationDateBeforeAndRemainingQuantityGreaterThanOrderByExpirationDateAsc(
            LocalDate date, BigDecimal quantity);

    @Query("select coalesce(sum(b.remainingQuantity), 0) from StockBatchEntity b where b.product.id = :productId")
    BigDecimal totalQuantity(@Param("productId") UUID productId);

    @Query("select coalesce(sum(b.remainingQuantity), 0) from StockBatchEntity b " +
            "where b.product.id = :productId and b.expirationDate >= :date")
    BigDecimal usableQuantity(@Param("productId") UUID productId, @Param("date") LocalDate date);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from StockBatchEntity b where b.product.id = :productId and b.remainingQuantity > 0 " +
            "order by b.expirationDate asc, b.receivedAt asc")
    List<StockBatchEntity> findAvailableForUpdate(@Param("productId") UUID productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from StockBatchEntity b where b.expirationDate < :date and b.remainingQuantity > 0 " +
            "order by b.expirationDate asc, b.receivedAt asc")
    List<StockBatchEntity> findExpiredForUpdate(@Param("date") LocalDate date);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from StockBatchEntity b where b.id = :id")
    Optional<StockBatchEntity> findByIdForUpdate(@Param("id") UUID id);
}
