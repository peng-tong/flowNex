package com.flownex.procurement.application;

import cn.dev33.satoken.stp.StpUtil;
import com.flownex.inventory.application.InventoryService;
import com.flownex.masterdata.application.MasterDataService;
import com.flownex.masterdata.infrastructure.MasterDataMapper;
import com.flownex.procurement.api.ProcurementDtos.CreatePurchaseOrderLine;
import com.flownex.procurement.api.ProcurementDtos.CreatePurchaseOrderRequest;
import com.flownex.procurement.api.ProcurementDtos.ReceivePurchaseOrderRequest;
import com.flownex.procurement.api.ProcurementDtos.ReceiptLineRequest;
import com.flownex.procurement.domain.ProcurementViews.PurchaseOrderDetail;
import com.flownex.procurement.domain.ProcurementViews.PurchaseOrderHeader;
import com.flownex.procurement.domain.ProcurementViews.PurchaseOrderSummary;
import com.flownex.procurement.domain.ProcurementViews.PurchaseReceiptResult;
import com.flownex.procurement.domain.PurchaseReceiptPolicy;
import com.flownex.procurement.infrastructure.ProcurementMapper;
import com.flownex.procurement.infrastructure.ProcurementMapper.LockedLine;
import com.flownex.procurement.infrastructure.ProcurementMapper.LockedOrder;
import com.flownex.procurement.infrastructure.ProcurementMapper.QuantityTotals;
import com.flownex.shared.api.BusinessException;
import com.flownex.shared.api.PageResponse;
import com.flownex.shared.application.DocumentNumberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class ProcurementService {

    private final ProcurementMapper mapper;
    private final MasterDataMapper masterDataMapper;
    private final MasterDataService masterDataService;
    private final InventoryService inventoryService;
    private final DocumentNumberService documentNumberService;
    private final PurchaseReceiptPolicy receiptPolicy = new PurchaseReceiptPolicy();

    public ProcurementService(
            ProcurementMapper mapper,
            MasterDataMapper masterDataMapper,
            MasterDataService masterDataService,
            InventoryService inventoryService,
            DocumentNumberService documentNumberService
    ) {
        this.mapper = mapper;
        this.masterDataMapper = masterDataMapper;
        this.masterDataService = masterDataService;
        this.inventoryService = inventoryService;
        this.documentNumberService = documentNumberService;
    }

    public PageResponse<PurchaseOrderSummary> purchaseOrders(
            String keyword,
            String status,
            int page,
            int pageSize
    ) {
        String normalizedKeyword = keyword == null ? "" : keyword.trim();
        String normalizedStatus = normalizeStatus(status, false);
        return new PageResponse<>(
                mapper.findPurchaseOrders(
                        normalizedKeyword,
                        normalizedStatus,
                        pageSize,
                        offset(page, pageSize)
                ),
                mapper.countPurchaseOrders(normalizedKeyword, normalizedStatus),
                page,
                pageSize
        );
    }

    public PurchaseOrderDetail detail(long id) {
        PurchaseOrderHeader header = mapper.findPurchaseOrderHeader(id)
                .orElseThrow(() -> BusinessException.notFound(
                        "PURCHASE_ORDER_NOT_FOUND",
                        "Purchase order does not exist"
                ));
        return new PurchaseOrderDetail(
                header.id(),
                header.orderNo(),
                header.supplierId(),
                header.supplierName(),
                header.warehouseId(),
                header.warehouseName(),
                header.status(),
                header.rejectionReason(),
                header.totalAmount(),
                header.submittedAt(),
                header.approvedAt(),
                header.createdAt(),
                mapper.findPurchaseOrderLines(id),
                mapper.findPurchaseReceipts(id)
        );
    }

    @Transactional
    public PurchaseOrderDetail create(
            CreatePurchaseOrderRequest request,
            long actorId
    ) {
        long supplierId = parseId(request.supplierId(), "SUPPLIER_NOT_FOUND");
        long warehouseId = parseId(request.warehouseId(), "WAREHOUSE_NOT_FOUND");
        if (!masterDataMapper.supplierIsActive(supplierId)) {
            throw BusinessException.badRequest("SUPPLIER_INACTIVE", "Supplier is not active");
        }
        if (!masterDataMapper.warehouseIsActive(warehouseId)) {
            throw BusinessException.badRequest("WAREHOUSE_INACTIVE", "Warehouse is not active");
        }

        Set<Long> uniqueSkus = new HashSet<>();
        for (CreatePurchaseOrderLine line : request.lines()) {
            long skuId = parseId(line.skuId(), "SKU_NOT_FOUND");
            if (!uniqueSkus.add(skuId)) {
                throw BusinessException.badRequest(
                        "PURCHASE_SKU_DUPLICATE",
                        "A SKU can appear only once in a purchase order"
                );
            }
            if (!masterDataMapper.skuIsActive(skuId)) {
                throw BusinessException.badRequest("SKU_INACTIVE", "SKU is not active");
            }
        }

        long orgId = Long.parseLong(masterDataService.currentOrganization().id());
        String orderNo = documentNumberService.next("PO");
        mapper.insertPurchaseOrder(orderNo, orgId, supplierId, warehouseId, actorId);
        long orderId = mapper.findPurchaseOrderId(orderNo);
        for (CreatePurchaseOrderLine line : request.lines()) {
            mapper.insertPurchaseOrderLine(
                    orderId,
                    Long.parseLong(line.skuId()),
                    line.orderedQty(),
                    line.unitPrice(),
                    actorId
            );
        }
        return detail(orderId);
    }

    @Transactional
    public PurchaseOrderDetail submit(long id, long actorId) {
        LockedOrder order = lockOrder(id);
        if (!Set.of("DRAFT", "REJECTED").contains(order.status())) {
            throw statusConflict(order.status(), "submit");
        }
        mapper.markSubmitted(id, actorId);
        return detail(id);
    }

    @Transactional
    public PurchaseOrderDetail withdraw(long id, long actorId) {
        LockedOrder order = lockOrder(id);
        if (!"PENDING_APPROVAL".equals(order.status())) {
            throw statusConflict(order.status(), "withdraw");
        }
        mapper.markDraft(id, actorId);
        return detail(id);
    }

    @Transactional
    public PurchaseOrderDetail approve(long id, long actorId) {
        LockedOrder order = lockOrder(id);
        if (!"PENDING_APPROVAL".equals(order.status())) {
            throw statusConflict(order.status(), "approve");
        }
        mapper.markApproved(id, actorId);
        return detail(id);
    }

    @Transactional
    public PurchaseOrderDetail reject(long id, String reason, long actorId) {
        LockedOrder order = lockOrder(id);
        if (!"PENDING_APPROVAL".equals(order.status())) {
            throw statusConflict(order.status(), "reject");
        }
        mapper.markRejected(id, reason.trim(), actorId);
        return detail(id);
    }

    @Transactional
    public PurchaseOrderDetail cancel(long id, long actorId) {
        LockedOrder order = lockOrder(id);
        if (!Set.of("DRAFT", "PENDING_APPROVAL", "APPROVED").contains(order.status())) {
            throw statusConflict(order.status(), "cancel");
        }
        QuantityTotals totals = mapper.findQuantityTotals(id);
        if (totals.receivedQty() > 0) {
            throw BusinessException.conflict(
                    "PURCHASE_ORDER_RECEIVED",
                    "A purchase order with receipts cannot be cancelled"
            );
        }
        mapper.markCancelled(id, actorId);
        return detail(id);
    }

    @Transactional
    public PurchaseReceiptResult receive(
            long id,
            ReceivePurchaseOrderRequest request,
            long actorId
    ) {
        LockedOrder order = lockOrder(id);
        if (!Set.of("APPROVED", "RECEIVING").contains(order.status())) {
            throw statusConflict(order.status(), "receive");
        }
        String receiptNo = documentNumberService.next("RCV");
        mapper.insertReceipt(receiptNo, id, order.warehouseId(), actorId);
        long receiptId = mapper.findReceiptId(receiptNo);
        long receivedNow = 0;

        Set<Long> uniqueLines = new HashSet<>();
        for (ReceiptLineRequest receiptLine : request.lines()) {
            long orderLineId = parseId(
                    receiptLine.purchaseOrderLineId(),
                    "PURCHASE_LINE_NOT_FOUND"
            );
            if (!uniqueLines.add(orderLineId)) {
                throw BusinessException.badRequest(
                        "RECEIPT_LINE_DUPLICATE",
                        "A purchase order line can appear only once in a receipt"
                );
            }
            LockedLine line = mapper.lockLine(id, orderLineId)
                    .orElseThrow(() -> BusinessException.notFound(
                            "PURCHASE_LINE_NOT_FOUND",
                            "Purchase order line does not exist"
                    ));
            long newReceived;
            try {
                newReceived = receiptPolicy.receive(
                        line.orderedQty(),
                        line.receivedQty(),
                        receiptLine.receivedQty()
                );
            } catch (IllegalArgumentException exception) {
                throw BusinessException.conflict(
                        "RECEIPT_QTY_EXCEEDS_ORDER",
                        "Receipt quantity exceeds the remaining ordered quantity"
                );
            }
            long targetLocationId = parseId(
                    receiptLine.targetLocationId(),
                    "LOCATION_NOT_FOUND"
            );
            if (!masterDataMapper.locationIsActiveInWarehouse(
                    targetLocationId,
                    order.warehouseId()
            )) {
                throw BusinessException.badRequest(
                        "LOCATION_INVALID",
                        "Target location is not active in the purchase order warehouse"
                );
            }
            mapper.insertReceiptLine(
                    receiptId,
                    orderLineId,
                    line.skuId(),
                    receiptLine.receivedQty(),
                    targetLocationId,
                    actorId
            );
            mapper.updateReceivedQty(orderLineId, newReceived, actorId);
            inventoryService.receiveStock(
                    line.skuId(),
                    order.warehouseId(),
                    targetLocationId,
                    receiptLine.receivedQty(),
                    "PURCHASE_RECEIPT",
                    receiptNo,
                    actorId
            );
            receivedNow += receiptLine.receivedQty();
        }

        QuantityTotals totals = mapper.findQuantityTotals(id);
        String nextStatus = totals.receivedQty() >= totals.orderedQty()
                ? "COMPLETED"
                : "RECEIVING";
        mapper.updateStatus(id, nextStatus, actorId);
        return new PurchaseReceiptResult(
                Long.toString(receiptId),
                receiptNo,
                nextStatus,
                receivedNow,
                totals.receivedQty(),
                totals.orderedQty()
        );
    }

    private LockedOrder lockOrder(long id) {
        return mapper.lockOrder(id)
                .orElseThrow(() -> BusinessException.notFound(
                        "PURCHASE_ORDER_NOT_FOUND",
                        "Purchase order does not exist"
                ));
    }

    private BusinessException statusConflict(String currentStatus, String action) {
        return BusinessException.conflict(
                "PURCHASE_ORDER_STATUS_CONFLICT",
                "Cannot " + action + " purchase order in status " + currentStatus
        );
    }

    private String normalizeStatus(String status, boolean allowEmpty) {
        if (status == null || status.isBlank()) {
            if (allowEmpty) {
                return "";
            }
            return "";
        }
        return status.trim().toUpperCase(Locale.ROOT);
    }

    private long parseId(String value, String errorCode) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw BusinessException.badRequest(errorCode, "Invalid identifier");
        }
    }

    private int offset(int page, int pageSize) {
        return (page - 1) * pageSize;
    }
}
