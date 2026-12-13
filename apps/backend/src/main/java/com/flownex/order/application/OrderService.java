package com.flownex.order.application;

import com.flownex.fulfillment.application.FulfillmentService;
import com.flownex.inventory.application.InventoryService;
import com.flownex.inventory.application.InventoryService.ReservedAllocation;
import com.flownex.masterdata.application.MasterDataService;
import com.flownex.masterdata.infrastructure.MasterDataMapper;
import com.flownex.order.api.OrderDtos.CreateOrderLine;
import com.flownex.order.api.OrderDtos.CreateOrderRequest;
import com.flownex.order.api.OrderDtos.SimulateOrderRequest;
import com.flownex.order.domain.OrderStatePolicy;
import com.flownex.order.domain.OrderStatus;
import com.flownex.order.domain.OrderViews.OrderDetail;
import com.flownex.order.domain.OrderViews.OrderHeader;
import com.flownex.order.domain.OrderViews.OrderSummary;
import com.flownex.order.infrastructure.OrderMapper;
import com.flownex.order.infrastructure.OrderMapper.AllocationStock;
import com.flownex.order.infrastructure.OrderMapper.LockedOrder;
import com.flownex.order.infrastructure.OrderMapper.LockedOrderLine;
import com.flownex.shared.api.BusinessException;
import com.flownex.shared.api.PageResponse;
import com.flownex.shared.application.DocumentNumberService;
import com.flownex.shared.application.OutboxService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderMapper mapper;
    private final MasterDataMapper masterDataMapper;
    private final MasterDataService masterDataService;
    private final InventoryService inventoryService;
    private final FulfillmentService fulfillmentService;
    private final DocumentNumberService documentNumberService;
    private final OutboxService outboxService;
    private final OrderStatePolicy statePolicy = new OrderStatePolicy();

    public OrderService(
            OrderMapper mapper,
            MasterDataMapper masterDataMapper,
            MasterDataService masterDataService,
            InventoryService inventoryService,
            FulfillmentService fulfillmentService,
            DocumentNumberService documentNumberService,
            OutboxService outboxService
    ) {
        this.mapper = mapper;
        this.masterDataMapper = masterDataMapper;
        this.masterDataService = masterDataService;
        this.inventoryService = inventoryService;
        this.fulfillmentService = fulfillmentService;
        this.documentNumberService = documentNumberService;
        this.outboxService = outboxService;
    }

    public PageResponse<OrderSummary> orders(
            String keyword,
            String status,
            String channelCode,
            int page,
            int pageSize
    ) {
        String normalizedKeyword = keyword == null ? "" : keyword.trim();
        String normalizedStatus = normalizeOptionalUpper(status);
        String normalizedChannel = normalizeOptionalUpper(channelCode);
        return new PageResponse<>(
                mapper.findOrders(
                        normalizedKeyword,
                        normalizedStatus,
                        normalizedChannel,
                        pageSize,
                        offset(page, pageSize)
                ),
                mapper.countOrders(
                        normalizedKeyword,
                        normalizedStatus,
                        normalizedChannel
                ),
                page,
                pageSize
        );
    }

    public OrderDetail detail(long id) {
        OrderHeader header = mapper.findOrderHeader(id)
                .orElseThrow(() -> BusinessException.notFound(
                        "ORDER_NOT_FOUND",
                        "Order does not exist"
                ));
        return new OrderDetail(
                header.id(),
                header.orderNo(),
                header.channelCode(),
                header.externalOrderNo(),
                header.status(),
                header.sourceType(),
                header.recipientName(),
                header.recipientPhone(),
                header.shippingAddress(),
                header.remark(),
                header.totalAmount(),
                header.createdAt(),
                mapper.findOrderLines(id),
                mapper.findAllocations(id)
        );
    }

    @Transactional
    public OrderDetail createManual(CreateOrderRequest request, long actorId) {
        return create(
                request.channelCode(),
                request.externalOrderNo(),
                "MANUAL",
                request.recipientName(),
                request.recipientPhone(),
                request.shippingAddress(),
                request.remark(),
                request.lines(),
                actorId
        );
    }

    @Transactional
    public OrderDetail createSimulated(SimulateOrderRequest request, long actorId) {
        return create(
                "SIMULATION",
                "SIM-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16),
                "CHANNEL",
                request.recipientName(),
                request.recipientPhone(),
                request.shippingAddress(),
                request.remark(),
                request.lines(),
                actorId
        );
    }

    @Transactional
    public OrderDetail createImported(
            String channelCode,
            String externalOrderNo,
            String recipientName,
            String recipientPhone,
            String shippingAddress,
            String remark,
            List<CreateOrderLine> lines,
            long actorId
    ) {
        return create(
                channelCode,
                externalOrderNo,
                "CSV",
                recipientName,
                recipientPhone,
                shippingAddress,
                remark,
                lines,
                actorId
        );
    }

    @Transactional
    public OrderDetail allocate(long id, long actorId) {
        LockedOrder order = lockOrder(id);
        if (!OrderStatus.PENDING_ALLOCATION.name().equals(order.status())) {
            throw statusConflict(order.status(), "allocate");
        }
        List<LockedOrderLine> lines = mapper.lockOrderLines(id);
        long warehouseId = masterDataMapper.findFirstActiveWarehouseId()
                .orElseThrow(() -> BusinessException.badRequest(
                        "WAREHOUSE_NOT_AVAILABLE",
                        "No active warehouse is available"
                ));

        for (LockedOrderLine line : lines) {
            List<ReservedAllocation> reservations = inventoryService.reserveForOrder(
                    warehouseId,
                    line.skuId(),
                    line.orderedQty(),
                    actorId
            );
            for (ReservedAllocation reservation : reservations) {
                mapper.insertAllocation(
                        id,
                        line.id(),
                        line.skuId(),
                        warehouseId,
                        reservation.locationId(),
                        reservation.quantity(),
                        actorId
                );
                long allocationId = mapper.findLatestAllocationId(
                        line.id(),
                        reservation.locationId()
                );
                fulfillmentService.createPickTask(
                        id,
                        line.id(),
                        allocationId,
                        line.skuId(),
                        reservation.locationId(),
                        reservation.quantity(),
                        actorId
                );
            }
            mapper.updateAllocatedQty(line.id(), line.orderedQty(), actorId);
        }

        mapper.updateStatus(id, OrderStatus.ALLOCATED.name(), actorId);
        outboxService.append(
                "order.allocated",
                "ORDER",
                order.orderNo(),
                Map.of(
                        "orderId", Long.toString(id),
                        "orderNo", order.orderNo(),
                        "status", OrderStatus.ALLOCATED.name()
                )
        );
        return detail(id);
    }

    @Transactional
    public OrderDetail cancel(long id, long actorId) {
        LockedOrder order = lockOrder(id);
        OrderStatus status;
        try {
            status = OrderStatus.valueOf(order.status());
        } catch (IllegalArgumentException exception) {
            throw statusConflict(order.status(), "cancel");
        }
        if (!statePolicy.canCancel(status)) {
            throw BusinessException.conflict(
                    "ORDER_CANCEL_NOT_ALLOWED",
                    "Only orders before picking can be cancelled"
            );
        }

        if (status == OrderStatus.ALLOCATED) {
            List<AllocationStock> allocations = mapper.lockAllocatedStocks(id);
            for (AllocationStock allocation : allocations) {
                inventoryService.releaseReservation(
                        allocation.stockId(),
                        allocation.allocatedQty(),
                        actorId
                );
                mapper.markAllocationReleased(allocation.allocationId());
                mapper.markPickTaskCancelled(allocation.allocationId());
            }
        }
        mapper.updateStatus(id, OrderStatus.CANCELLED.name(), actorId);
        outboxService.append(
                "order.cancelled",
                "ORDER",
                order.orderNo(),
                Map.of(
                        "orderId", Long.toString(id),
                        "orderNo", order.orderNo(),
                        "status", OrderStatus.CANCELLED.name()
                )
        );
        return detail(id);
    }

    public LockedOrder lockOrder(long id) {
        return mapper.lockOrder(id)
                .orElseThrow(() -> BusinessException.notFound(
                        "ORDER_NOT_FOUND",
                        "Order does not exist"
                ));
    }

    private OrderDetail create(
            String channelCode,
            String externalOrderNo,
            String sourceType,
            String recipientName,
            String recipientPhone,
            String shippingAddress,
            String remark,
            List<CreateOrderLine> lines,
            long actorId
    ) {
        String normalizedChannel = channelCode.trim().toUpperCase(Locale.ROOT);
        String normalizedExternalNo = externalOrderNo.trim();
        if (mapper.countByChannelExternal(normalizedChannel, normalizedExternalNo) > 0) {
            throw BusinessException.conflict(
                    "ORDER_DUPLICATE",
                    "The channel and external order number already exist"
            );
        }

        Set<Long> uniqueSkus = new HashSet<>();
        for (CreateOrderLine line : lines) {
            long skuId = parseId(line.skuId(), "SKU_NOT_FOUND");
            if (!uniqueSkus.add(skuId)) {
                throw BusinessException.badRequest(
                        "ORDER_SKU_DUPLICATE",
                        "A SKU can appear only once in an order"
                );
            }
            if (!masterDataMapper.skuIsActive(skuId)) {
                throw BusinessException.badRequest("SKU_INACTIVE", "SKU is not active");
            }
        }

        long orgId = Long.parseLong(masterDataService.currentOrganization().id());
        String orderNo = documentNumberService.next("SO");
        try {
            mapper.insertOrder(
                    orderNo,
                    orgId,
                    normalizedChannel,
                    normalizedExternalNo,
                    sourceType,
                    recipientName.trim(),
                    recipientPhone.trim(),
                    shippingAddress.trim(),
                    blankToNull(remark),
                    actorId
            );
        } catch (DataIntegrityViolationException exception) {
            throw BusinessException.conflict(
                    "ORDER_DUPLICATE",
                    "The channel and external order number already exist"
            );
        }
        long orderId = mapper.findOrderId(orderNo);
        for (CreateOrderLine line : lines) {
            mapper.insertOrderLine(
                    orderId,
                    Long.parseLong(line.skuId()),
                    line.orderedQty(),
                    line.unitPrice(),
                    actorId
            );
        }
        outboxService.append(
                "order.created",
                "ORDER",
                orderNo,
                Map.of(
                        "orderId", Long.toString(orderId),
                        "orderNo", orderNo,
                        "channelCode", normalizedChannel,
                        "externalOrderNo", normalizedExternalNo
                )
        );
        return detail(orderId);
    }

    private BusinessException statusConflict(String status, String action) {
        return BusinessException.conflict(
                "ORDER_STATUS_CONFLICT",
                "Cannot " + action + " order in status " + status
        );
    }

    private long parseId(String value, String errorCode) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw BusinessException.badRequest(errorCode, "Invalid identifier");
        }
    }

    private String normalizeOptionalUpper(String value) {
        return value == null || value.isBlank()
                ? ""
                : value.trim().toUpperCase(Locale.ROOT);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private int offset(int page, int pageSize) {
        return (page - 1) * pageSize;
    }
}
