package com.fastfood.network.inventory.service;

import com.fastfood.network.inventory.domain.BatchConsumption;
import com.fastfood.network.inventory.domain.InventoryDomainService;
import com.fastfood.network.inventory.domain.StockBatch;
import com.fastfood.network.inventory.dto.InventoryCountInfo;
import com.fastfood.network.inventory.dto.InventoryCountLineInfo;
import com.fastfood.network.inventory.dto.PagedResponse;
import com.fastfood.network.inventory.dto.StockBatchInfo;
import com.fastfood.network.inventory.dto.StockMovementInfo;
import com.fastfood.network.inventory.dto.StockSummaryInfo;
import com.fastfood.network.inventory.dto.StockAlertInfo;
import com.fastfood.network.inventory.persistence.entity.StockAlertEntity;
import com.fastfood.network.inventory.persistence.entity.InventoryCountEntity;
import com.fastfood.network.inventory.persistence.entity.InventoryCountLineEntity;
import com.fastfood.network.inventory.persistence.entity.ProductEntity;
import com.fastfood.network.inventory.persistence.entity.StockBatchEntity;
import com.fastfood.network.inventory.persistence.entity.StockMovementEntity;
import com.fastfood.network.inventory.persistence.repository.InventoryCountJpaRepository;
import com.fastfood.network.inventory.persistence.repository.InventoryCountLineJpaRepository;
import com.fastfood.network.inventory.persistence.repository.ProductJpaRepository;
import com.fastfood.network.inventory.persistence.repository.StockBatchJpaRepository;
import com.fastfood.network.inventory.persistence.repository.StockMovementJpaRepository;
import com.fastfood.network.inventory.persistence.repository.StockAlertJpaRepository;
import com.fastfood.network.shared.domain.BusinessRuleViolationException;
import com.fastfood.network.shared.web.ResourceNotFoundException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final ProductJpaRepository products;
    private final StockBatchJpaRepository batches;
    private final StockMovementJpaRepository movements;
    private final InventoryCountJpaRepository counts;
    private final InventoryCountLineJpaRepository countLines;
    private final StockAlertJpaRepository alerts;
    private final StockAlertService stockAlertService;
    private final ZoneId restaurantZone;
    private final InventoryDomainService inventoryDomainService = new InventoryDomainService();

    public InventoryService(ProductJpaRepository products,
                            StockBatchJpaRepository batches,
                            StockMovementJpaRepository movements,
                            InventoryCountJpaRepository counts,
                            InventoryCountLineJpaRepository countLines,
                            StockAlertJpaRepository alerts,
                            StockAlertService stockAlertService,
                            @Value("${app.restaurant.timezone:UTC}") String timezone) {
        this.products = products;
        this.batches = batches;
        this.movements = movements;
        this.counts = counts;
        this.countLines = countLines;
        this.alerts = alerts;
        this.stockAlertService = stockAlertService;
        this.restaurantZone = ZoneId.of(timezone);
    }

    @Transactional(readOnly = true)
    public List<StockSummaryInfo> getStockSummary() {
        LocalDate today = LocalDate.now(restaurantZone);
        return products.findAllByActiveTrueOrderByNameAsc().stream().map(product -> {
            BigDecimal total = batches.totalQuantity(product.getId());
            BigDecimal usable = batches.usableQuantity(product.getId(), today);
            return new StockSummaryInfo(product.getId(), product.getName(), product.getUnit(),
                    total, usable, product.getCriticalStockLevel(),
                    usable.compareTo(product.getCriticalStockLevel()) < 0);
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<StockSummaryInfo> getCriticalStock() {
        return getStockSummary().stream().filter(StockSummaryInfo::critical).toList();
    }

    @Transactional(readOnly = true)
    public List<StockBatchInfo> getBatches(UUID productId) {
        ProductEntity product = products.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Продукт не найден: " + productId));
        return batches.findAllByProduct_IdOrderByExpirationDateAscReceivedAtAsc(productId).stream()
                .map(batch -> toBatchInfo(batch, product.getName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public PagedResponse<StockBatchInfo> getBatches(UUID productId, int page, int size) {
        ProductEntity product = products.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Продукт не найден: " + productId));
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.max(Math.min(size, 100), 1));
        Page<StockBatchEntity> rows = batches.findAllByProduct_IdOrderByExpirationDateAscReceivedAtAsc(
                productId, pageable);
        List<StockBatchInfo> content = rows.getContent().stream()
                .map(batch -> toBatchInfo(batch, product.getName()))
                .toList();
        return new PagedResponse<>(content, rows.getNumber(), rows.getSize(),
                rows.getTotalElements(), rows.getTotalPages());
    }

    @Transactional(readOnly = true)
    public List<StockMovementInfo> getMovements(UUID productId) {
        List<StockMovementEntity> rows = productId == null
                ? movements.findTop100ByOrderByOccurredAtDesc()
                : movements.findTop100ByBatch_Product_IdOrderByOccurredAtDesc(productId);
        return rows.stream().map(row -> new StockMovementInfo(row.getId(), row.getBatch().getId(),
                row.getBatch().getProduct().getId(), row.getBatch().getProduct().getName(),
                row.getMovementType(), row.getQuantity(), row.getReferenceId(), row.getOccurredAt(), row.getNote()))
                .toList();
    }

    @Transactional(readOnly = true)
    public PagedResponse<StockMovementInfo> getMovements(UUID productId, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.max(Math.min(size, 100), 1));
        Page<StockMovementEntity> rows = productId == null
                ? movements.findAllByOrderByOccurredAtDesc(pageable)
                : movements.findAllByBatch_Product_IdOrderByOccurredAtDesc(productId, pageable);
        List<StockMovementInfo> content = rows.getContent().stream()
                .map(row -> new StockMovementInfo(row.getId(), row.getBatch().getId(),
                        row.getBatch().getProduct().getId(), row.getBatch().getProduct().getName(),
                        row.getMovementType(), row.getQuantity(), row.getReferenceId(),
                        row.getOccurredAt(), row.getNote()))
                .toList();
        return new PagedResponse<>(content, rows.getNumber(), rows.getSize(),
                rows.getTotalElements(), rows.getTotalPages());
    }

    @Transactional
    public List<StockBatchInfo> consume(UUID productId, BigDecimal quantity, String note) {
        if (quantity == null || quantity.signum() <= 0) {
            throw new BusinessRuleViolationException("Количество расхода должно быть положительным.");
        }
        ProductEntity product = products.findById(productId)
                .filter(ProductEntity::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Продукт не найден: " + productId));
        LocalDate today = LocalDate.now(restaurantZone);
        List<StockBatchEntity> available = batches.findAvailableForUpdate(productId);
        BigDecimal usableBefore = available.stream().filter(batch -> !batch.getExpirationDate().isBefore(today))
                .map(StockBatchEntity::getRemainingQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<StockBatch> domainBatches = available.stream()
                .filter(batch -> !batch.getExpirationDate().isBefore(today))
                .map(batch -> new StockBatch(batch.getId(), productId,
                        batch.getExpirationDate(), batch.getReceivedAt(), batch.getRemainingQuantity()))
                .toList();

        // The domain service checks total availability and applies FEFO before persistence is changed.
        List<BatchConsumption> consumption = inventoryDomainService.consumeFefo(productId,
                domainBatches, quantity, today);
        java.util.Map<UUID, StockBatchEntity> entitiesById = available.stream()
                .collect(java.util.stream.Collectors.toMap(StockBatchEntity::getId, batch -> batch));
        List<StockBatchInfo> changed = new ArrayList<>();
        for (BatchConsumption item : consumption) {
            StockBatchEntity batch = entitiesById.get(item.batchId());
            batch.consume(item.quantity());
            movements.save(new StockMovementEntity(UUID.randomUUID(), batch, "CONSUMPTION", item.quantity(),
                    null, Instant.now(), note));
            changed.add(toBatchInfo(batch, product.getName()));
        }
        stockAlertService.reconcile(productId, usableBefore);
        return List.copyOf(changed);
    }

    @Transactional(readOnly = true)
    public List<StockAlertInfo> getActiveAlerts() {
        return alerts.findAllByResolvedAtIsNullOrderByCreatedAtAsc().stream()
                .map(alert -> new StockAlertInfo(alert.getId(), alert.getProductId(),
                        alert.getProductName(), alert.getUsableQuantity(), alert.getCriticalStockLevel(), alert.getCreatedAt()))
                .toList();
    }

    @Transactional
    public int writeOffExpired(LocalDate asOfDate) {
        LocalDate date = asOfDate == null ? LocalDate.now(restaurantZone) : asOfDate;
        List<StockBatchEntity> expired = batches.findExpiredForUpdate(date);
        java.util.Map<UUID, BigDecimal> usableBefore = new java.util.HashMap<>();
        expired.stream().map(batch -> batch.getProduct().getId()).distinct()
                .forEach(id -> usableBefore.put(id, stockAlertService.usableNow(id)));
        int writtenOff = 0;
        for (StockBatchEntity batch : expired) {
            BigDecimal quantity = batch.getRemainingQuantity();
            if (quantity.signum() <= 0) continue;
            batch.consume(quantity);
            movements.save(new StockMovementEntity(UUID.randomUUID(), batch, "EXPIRY_WRITE_OFF", quantity,
                    null, Instant.now(), "Списание просроченной партии на дату " + date));
            writtenOff++;
        }
        usableBefore.forEach(stockAlertService::reconcile);
        return writtenOff;
    }

    @Transactional
    public InventoryCountInfo createCount() {
        Instant now = Instant.now();
        InventoryCountEntity count = counts.save(new InventoryCountEntity(UUID.randomUUID(), now));
        List<StockBatchEntity> currentBatches = batches.findAllByRemainingQuantityGreaterThanOrderByExpirationDateAscReceivedAtAsc(BigDecimal.ZERO);
        for (StockBatchEntity batch : currentBatches) {
            countLines.save(new InventoryCountLineEntity(UUID.randomUUID(), count, batch));
        }
        return getCount(count.getId());
    }

    @Transactional(readOnly = true)
    public InventoryCountInfo getCount(UUID countId) {
        InventoryCountEntity count = counts.findById(countId)
                .orElseThrow(() -> new ResourceNotFoundException("Инвентаризация не найдена: " + countId));
        List<InventoryCountLineInfo> lines = countLines.findAllByInventoryCount_Id(countId).stream()
                .map(this::toCountLineInfo).toList();
        return new InventoryCountInfo(count.getId(), count.getStatus(), count.getStartedAt(),
                count.getCompletedAt(), lines);
    }

    @Transactional
    public InventoryCountInfo setCountedQuantity(UUID countId, UUID lineId, BigDecimal quantity) {
        InventoryCountEntity count = counts.findById(countId)
                .orElseThrow(() -> new ResourceNotFoundException("Инвентаризация не найдена: " + countId));
        if (!"IN_PROGRESS".equals(count.getStatus())) {
            throw new BusinessRuleViolationException("Изменять можно только незавершённую инвентаризацию.");
        }
        InventoryCountLineEntity line = countLines.findByIdAndInventoryCount_Id(lineId, countId)
                .orElseThrow(() -> new ResourceNotFoundException("Строка инвентаризации не найдена: " + lineId));
        line.setCountedQuantity(quantity);
        countLines.save(line);
        return getCount(countId);
    }

    @Transactional
    public InventoryCountInfo completeCount(UUID countId) {
        InventoryCountEntity count = counts.findById(countId)
                .orElseThrow(() -> new ResourceNotFoundException("Инвентаризация не найдена: " + countId));
        if (!"IN_PROGRESS".equals(count.getStatus())) {
            throw new BusinessRuleViolationException("Инвентаризация уже обработана.");
        }
        List<InventoryCountLineEntity> lines = countLines.findAllByInventoryCount_Id(countId);
        java.util.Map<UUID, BigDecimal> usableBefore = new java.util.HashMap<>();
        lines.stream().map(line -> line.getBatch().getProduct().getId()).distinct()
                .forEach(id -> usableBefore.put(id, stockAlertService.usableNow(id)));
        boolean newBatchAppeared = batches.findAll().stream()
                .anyMatch(batch -> batch.getReceivedAt().isAfter(count.getStartedAt()));
        if (newBatchAppeared) {
            throw new BusinessRuleViolationException("Во время инвентаризации поступила новая партия. Создайте новую инвентаризацию.");
        }
        if (lines.stream().anyMatch(line -> line.getCountedQuantity() == null)) {
            throw new BusinessRuleViolationException("Сначала укажите фактическое количество по всем строкам.");
        }

        // Validate every version before changing anything: a stale count must not overwrite newer stock movements.
        for (InventoryCountLineEntity line : lines) {
            StockBatchEntity current = batches.findByIdForUpdate(line.getBatch().getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Складская партия не найдена."));
            if (!line.getBatchVersionAtCount().equals(current.getVersion())) {
                throw new BusinessRuleViolationException("Остаток партии изменился после подсчёта. Создайте новую инвентаризацию.");
            }
        }

        Instant now = Instant.now();
        for (InventoryCountLineEntity line : lines) {
            StockBatchEntity batch = batches.findByIdForUpdate(line.getBatch().getId()).orElseThrow();
            BigDecimal oldQuantity = batch.getRemainingQuantity();
            BigDecimal newQuantity = line.getCountedQuantity();
            BigDecimal difference = newQuantity.subtract(oldQuantity);
            batch.setRemainingQuantity(newQuantity);
            if (difference.signum() != 0) {
                String note = difference.signum() > 0 ? "Корректировка: увеличение остатка" : "Корректировка: уменьшение остатка";
                movements.save(new StockMovementEntity(UUID.randomUUID(), batch, "COUNT_ADJUSTMENT",
                        difference.abs(), countId, now, note));
            }
            line.markApplied(now);
        }
        count.complete(now);
        counts.save(count);
        usableBefore.forEach(stockAlertService::reconcile);
        return getCount(countId);
    }

    private StockBatchInfo toBatchInfo(StockBatchEntity batch, String productName) {
        return new StockBatchInfo(batch.getId(), batch.getProduct().getId(), productName,
                batch.getReceivedQuantity(), batch.getRemainingQuantity(), batch.getExpirationDate(), batch.getReceivedAt());
    }

    private InventoryCountLineInfo toCountLineInfo(InventoryCountLineEntity line) {
        StockBatchEntity batch = line.getBatch();
        return new InventoryCountLineInfo(line.getId(), batch.getId(), batch.getProduct().getName(),
                batch.getProduct().getUnit(), batch.getExpirationDate(), line.getExpectedQuantity(),
                line.getCountedQuantity(), line.getAppliedAt() != null);
    }
}
