package com.fastfood.network.purchasing.repository;

import com.fastfood.network.purchasing.domain.PurchaseOrder;
import com.fastfood.network.purchasing.domain.PurchaseOrderStatus;
import com.fastfood.network.purchasing.dto.DeliveryLineInfo;
import com.fastfood.network.purchasing.dto.ProductInfo;
import com.fastfood.network.purchasing.dto.PurchaseOrderInfo;
import com.fastfood.network.purchasing.dto.SupplierInfo;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Interface used by the purchasing service; the JPA class implements it for PostgreSQL. */
public interface PurchaseRepository {
    List<SupplierInfo> findSuppliers();
    List<ProductInfo> findProducts();
    boolean supplierExists(UUID supplierId);
    boolean productExists(UUID productId);
    void createDraft(UUID orderId, UUID supplierId);
    PurchaseOrder findOrderForUpdate(UUID orderId);
    void saveLine(UUID orderId, UUID productId, java.math.BigDecimal quantity);
    void removeLine(UUID orderId, UUID productId);
    void updateStatus(UUID orderId, PurchaseOrderStatus status);
    void createDelivery(UUID orderId, UUID deliveryId);
    void markDeliveryArrived(UUID orderId);
    List<DeliveryLineInfo> findDeliveryLines(UUID orderId);
    void acceptDeliveryLine(UUID deliveryLineId, LocalDate expirationDate);
    void returnDelivery(UUID orderId);
    PurchaseOrderInfo findOrderInfo(UUID orderId);
    List<PurchaseOrderInfo> findAllOrderInfo();
    com.fastfood.network.purchasing.dto.PagedPurchaseOrders findAllOrderInfo(int page, int size);
}
