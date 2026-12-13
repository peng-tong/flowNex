package com.flownex.inventory.application;

import com.flownex.inventory.api.InventoryDtos.AdjustmentLineRequest;
import com.flownex.inventory.api.InventoryDtos.CreateAdjustmentRequest;
import com.flownex.inventory.domain.InventoryViews.AdjustmentView;
import com.flownex.inventory.domain.InventoryViews.LedgerView;
import com.flownex.inventory.domain.InventoryViews.StockView;
import com.flownex.inventory.domain.StockAllocation;
import com.flownex.inventory.domain.StockAllocationPolicy;
import com.flownex.inventory.domain.StockCandidate;
import com.flownex.inventory.infrastructure.InventoryMapper;
import com.flownex.inventory.infrastructure.InventoryMapper.AvailableStock;
import com.flownex.inventory.infrastructure.InventoryMapper.LockedStock;
import com.flownex.inventory.infrastructure.InventoryMapper.StockIdentity;
import com.flownex.masterdata.infrastructure.MasterDataMapper;
import com.flownex.shared.api.BusinessException;
import com.flownex.shared.api.PageResponse;
import com.flownex.shared.application.DocumentNumberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class InventoryService {

    private final InventoryMapper mapper;
    private final MasterDataMapper masterDataMapper;
    private final DocumentNumberService documentNumberService;
    private final StockAllocationPolicy allocationPolicy = new StockAllocationPolicy();

    public InventoryService(
            InventoryMapper mapper,
            MasterDataMapper masterDataMapper,
            DocumentNumberService documentNumberService
    ) {
        this.mapper = mapper;
        this.masterDataMapper = masterDataMapper;
        this.documentNumberService = documentNumberService;
    }

    public PageResponse<StockView> stocks(
            Long skuId,
            Long warehouseId,
            Long locationId,
            int page,
            int pageSize
    ) {
        return new PageResponse<>(
                mapper.findStocks(
                        skuId,
                        warehouseId,
                        locationId,
                        pageSize,
                        offset(page, pageSize)
                ),
                mapper.countStocks(skuId, warehouseId, locationId),
                page,
                pageSize
        );
    }

    public PageResponse<LedgerView> ledger(
            Long skuId,
            Long warehouseId,
            Long locationId,
            String ledgerType,
            int page,
            int pageSize
    ) {
        String normalizedType = ledgerType == null ? "" : ledgerType.trim().toUpperCase();
        return new PageResponse<>(
                mapper.findLedger(
                        skuId,
                        warehouseId,
                        locationId,
                        normalizedType,
                        pageSize,
                        offset(page, pageSize)
                ),
                mapper.countLedger(skuId, warehouseId, locationId, normalizedType),
                page,
                pageSize
        );
    }

    @Transactional
    public AdjustmentView createAdjustment(
            CreateAdjustmentRequest request,
            long actorId
    ) {
        String adjustmentNo = documentNumberService.next("ADJ");
        mapper.insertAdjustment(adjustmentNo, request.reason().trim(), actorId);
        long adjustmentId = mapper.findAdjustmentId(adjustmentNo);

        for (AdjustmentLineRequest line : request.lines()) {
            long skuId = parseId(line.skuId(), "SKU_NOT_FOUND");
            long warehouseId = parseId(line.warehouseId(), "WAREHOUSE_NOT_FOUND");
            long locationId = parseId(line.locationId(), "LOCATION_NOT_FOUND");
            validatePosition(skuId, warehouseId, locationId);
            if (line.adjustmentQty() == 0) {
                throw BusinessException.badRequest(
                        "ADJUSTMENT_QTY_ZERO",
                        "Adjustment quantity cannot be zero"
                );
            }
            mapper.insertAdjustmentLine(
                    adjustmentId,
                    skuId,
                    warehouseId,
                    locationId,
                    line.adjustmentQty(),
                    actorId
            );
            applyDelta(
                    "ADJUSTMENT",
                    skuId,
                    warehouseId,
                    locationId,
                    line.adjustmentQty(),
                    "INVENTORY_ADJUSTMENT",
                    adjustmentNo,
                    actorId
            );
        }

        return mapper.findAdjustment(adjustmentId).orElseThrow();
    }

    public PageResponse<AdjustmentView> adjustments(int page, int pageSize) {
        return new PageResponse<>(
                mapper.findAdjustments(pageSize, offset(page, pageSize)),
                mapper.countAdjustments(),
                page,
                pageSize
        );
    }

    @Transactional
    public LockedStock receiveStock(
            long skuId,
            long warehouseId,
            long locationId,
            long quantity,
            String sourceDocType,
            String sourceDocNo,
            long actorId
    ) {
        if (quantity <= 0) {
            throw BusinessException.badRequest(
                    "RECEIPT_QTY_INVALID",
                    "Received quantity must be positive"
            );
        }
        validatePosition(skuId, warehouseId, locationId);
        LockedStock locked = ensureAndLock(skuId, warehouseId, locationId, actorId);
        long after = Math.addExact(locked.onHandQty(), quantity);
        mapper.updateStock(locked.id(), after, locked.allocatedQty(), actorId);
        mapper.insertLedger(
                "PURCHASE_RECEIPT",
                skuId,
                warehouseId,
                locationId,
                quantity,
                locked.onHandQty(),
                after,
                sourceDocType,
                sourceDocNo,
                actorId
        );
        return new LockedStock(locked.id(), locationId, after, locked.allocatedQty());
    }

    @Transactional
    public List<ReservedAllocation> reserveForOrder(
            long warehouseId,
            long skuId,
            long requiredQuantity,
            long actorId
    ) {
        List<AvailableStock> candidates = mapper.lockAvailableStocks(warehouseId, skuId);
        List<StockCandidate> domainCandidates = candidates.stream()
                .map(candidate -> new StockCandidate(
                        candidate.locationId(),
                        candidate.availableQty()
                ))
                .toList();

        List<StockAllocation> allocations;
        try {
            allocations = allocationPolicy.allocate(domainCandidates, requiredQuantity);
        } catch (IllegalArgumentException exception) {
            throw BusinessException.conflict(
                    "INVENTORY_INSUFFICIENT",
                    "Available inventory is insufficient"
            );
        }

        return allocations.stream()
                .map(allocation -> reserveCandidate(
                        candidates,
                        allocation,
                        warehouseId,
                        skuId,
                        actorId
                ))
                .toList();
    }

    @Transactional
    public void releaseReservation(long stockId, long quantity, long actorId) {
        LockedStock stock = mapper.lockStockById(stockId)
                .orElseThrow(() -> BusinessException.notFound(
                        "STOCK_NOT_FOUND",
                        "Inventory stock row does not exist"
                ));
        if (quantity <= 0 || stock.allocatedQty() < quantity) {
            throw BusinessException.conflict(
                    "INVENTORY_RELEASE_INVALID",
                    "Released quantity exceeds allocated quantity"
            );
        }
        mapper.updateStock(
                stock.id(),
                stock.onHandQty(),
                stock.allocatedQty() - quantity,
                actorId
        );
    }

    @Transactional
    public void shipReservation(
            long stockId,
            long quantity,
            String sourceDocNo,
            long actorId
    ) {
        LockedStock stock = mapper.lockStockById(stockId)
                .orElseThrow(() -> BusinessException.notFound(
                        "STOCK_NOT_FOUND",
                        "Inventory stock row does not exist"
                ));
        if (quantity <= 0
                || stock.onHandQty() < quantity
                || stock.allocatedQty() < quantity) {
            throw BusinessException.conflict(
                    "INVENTORY_SHIP_INVALID",
                    "Shipped quantity exceeds on-hand or allocated quantity"
            );
        }
        StockIdentity identity = mapper.findStockIdentity(stockId)
                .orElseThrow(() -> BusinessException.notFound(
                        "STOCK_NOT_FOUND",
                        "Inventory stock row does not exist"
                ));
        long after = stock.onHandQty() - quantity;
        mapper.updateStock(
                stock.id(),
                after,
                stock.allocatedQty() - quantity,
                actorId
        );
        mapper.insertLedger(
                "ORDER_SHIPMENT",
                identity.skuId(),
                identity.warehouseId(),
                stock.locationId(),
                -quantity,
                stock.onHandQty(),
                after,
                "SHIPMENT",
                sourceDocNo,
                actorId
        );
    }

    public record ReservedAllocation(
            long stockId,
            long locationId,
            long quantity
    ) {
    }

    private ReservedAllocation reserveCandidate(
            List<AvailableStock> candidates,
            StockAllocation allocation,
            long warehouseId,
            long skuId,
            long actorId
    ) {
        AvailableStock candidate = candidates.stream()
                .filter(item -> item.locationId() == allocation.locationId())
                .findFirst()
                .orElseThrow();
        LockedStock stock = mapper.lockStockById(candidate.id()).orElseThrow();
        long available = stock.onHandQty() - stock.allocatedQty();
        if (available < allocation.quantity()) {
            throw BusinessException.conflict(
                    "INVENTORY_INSUFFICIENT",
                    "Available inventory changed while allocating"
            );
        }
        mapper.updateStock(
                stock.id(),
                stock.onHandQty(),
                stock.allocatedQty() + allocation.quantity(),
                actorId
        );
        return new ReservedAllocation(
                stock.id(),
                stock.locationId(),
                allocation.quantity()
        );
    }

    private void applyDelta(
            String ledgerType,
            long skuId,
            long warehouseId,
            long locationId,
            long delta,
            String sourceDocType,
            String sourceDocNo,
            long actorId
    ) {
        LockedStock stock = ensureAndLock(skuId, warehouseId, locationId, actorId);
        long after = stock.onHandQty() + delta;
        if (after < 0 || after < stock.allocatedQty()) {
            throw BusinessException.conflict(
                    "INVENTORY_ADJUSTMENT_INVALID",
                    "Adjustment would make on-hand stock below zero or allocated quantity"
            );
        }
        mapper.updateStock(stock.id(), after, stock.allocatedQty(), actorId);
        mapper.insertLedger(
                ledgerType,
                skuId,
                warehouseId,
                locationId,
                delta,
                stock.onHandQty(),
                after,
                sourceDocType,
                sourceDocNo,
                actorId
        );
    }

    private LockedStock ensureAndLock(
            long skuId,
            long warehouseId,
            long locationId,
            long actorId
    ) {
        mapper.ensureStockRow(skuId, warehouseId, locationId, actorId);
        return mapper.lockStock(skuId, warehouseId, locationId)
                .orElseThrow(() -> BusinessException.conflict(
                        "STOCK_LOCK_FAILED",
                        "Unable to lock inventory stock row"
                ));
    }

    private void validatePosition(long skuId, long warehouseId, long locationId) {
        if (!masterDataMapper.skuIsActive(skuId)) {
            throw BusinessException.badRequest("SKU_INACTIVE", "SKU is not active");
        }
        if (!masterDataMapper.locationIsActiveInWarehouse(locationId, warehouseId)) {
            throw BusinessException.badRequest(
                    "LOCATION_INVALID",
                    "Location is not active in the warehouse"
            );
        }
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
