package com.flownex.fulfillment.application;

import com.flownex.fulfillment.api.FulfillmentDtos.ShipOrderRequest;
import com.flownex.fulfillment.domain.FulfillmentViews.PickTaskView;
import com.flownex.fulfillment.domain.FulfillmentViews.ShipmentView;
import com.flownex.fulfillment.infrastructure.FulfillmentMapper;
import com.flownex.fulfillment.infrastructure.FulfillmentMapper.LockedTask;
import com.flownex.inventory.application.InventoryService;
import com.flownex.order.domain.OrderStatus;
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

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class FulfillmentService {

    private final FulfillmentMapper mapper;
    private final OrderMapper orderMapper;
    private final InventoryService inventoryService;
    private final DocumentNumberService documentNumberService;
    private final OutboxService outboxService;

    public FulfillmentService(
            FulfillmentMapper mapper,
            OrderMapper orderMapper,
            InventoryService inventoryService,
            DocumentNumberService documentNumberService,
            OutboxService outboxService
    ) {
        this.mapper = mapper;
        this.orderMapper = orderMapper;
        this.inventoryService = inventoryService;
        this.documentNumberService = documentNumberService;
        this.outboxService = outboxService;
    }

    public PageResponse<PickTaskView> pickTasks(
            String keyword,
            String status,
            int page,
            int pageSize
    ) {
        String normalizedKeyword = keyword == null ? "" : keyword.trim();
        String normalizedStatus = status == null
                ? ""
                : status.trim().toUpperCase(Locale.ROOT);
        return new PageResponse<>(
                mapper.findPickTasks(
                        normalizedKeyword,
                        normalizedStatus,
                        pageSize,
                        offset(page, pageSize)
                ),
                mapper.countPickTasks(normalizedKeyword, normalizedStatus),
                page,
                pageSize
        );
    }

    public PageResponse<ShipmentView> shipments(int page, int pageSize) {
        return new PageResponse<>(
                mapper.findShipments(pageSize, offset(page, pageSize)),
                mapper.countShipments(),
                page,
                pageSize
        );
    }

    @Transactional
    public PickTaskView startPickTask(long taskId, long actorId) {
        LockedTask task = lockTask(taskId);
        if (!"PENDING".equals(task.status())) {
            throw taskStatusConflict(task.status(), "start");
        }

        LockedOrder order = lockOrder(task.orderId());
        if (OrderStatus.ALLOCATED.name().equals(order.status())) {
            orderMapper.updateStatus(
                    order.id(),
                    OrderStatus.PICKING.name(),
                    actorId
            );
        } else if (!OrderStatus.PICKING.name().equals(order.status())) {
            throw orderStatusConflict(order.status(), "start picking");
        }

        mapper.markTaskPicking(taskId);
        return taskView(taskId);
    }

    @Transactional
    public PickTaskView completePickTask(
            long taskId,
            long pickedQty,
            long actorId
    ) {
        LockedTask task = lockTask(taskId);
        if (!"PICKING".equals(task.status())) {
            throw taskStatusConflict(task.status(), "complete");
        }
        if (pickedQty != task.expectedQty()) {
            throw BusinessException.badRequest(
                    "PICK_QUANTITY_MISMATCH",
                    "The picked quantity must equal the expected quantity"
            );
        }

        LockedOrder order = lockOrder(task.orderId());
        if (!OrderStatus.PICKING.name().equals(order.status())) {
            throw orderStatusConflict(order.status(), "complete picking");
        }

        mapper.markTaskPicked(taskId, pickedQty);
        mapper.markAllocationPicked(task.allocationId(), pickedQty);
        if (mapper.countUnfinishedTasks(task.orderId()) == 0) {
            orderMapper.updateStatus(
                    task.orderId(),
                    OrderStatus.PICKED.name(),
                    actorId
            );
        }
        return taskView(taskId);
    }

    @Transactional
    public ShipmentView ship(
            long orderId,
            ShipOrderRequest request,
            long actorId
    ) {
        LockedOrder order = lockOrder(orderId);
        String carrier = request.carrier().trim();
        String trackingNo = request.trackingNo().trim();
        ShipmentView existing = mapper.findShipmentByOrder(orderId).orElse(null);

        if (existing != null) {
            if (existing.carrier().equals(carrier)
                    && existing.trackingNo().equals(trackingNo)) {
                return existing;
            }
            throw BusinessException.conflict(
                    "ORDER_ALREADY_SHIPPED",
                    "The order already has a different shipment"
            );
        }
        if (!OrderStatus.PICKED.name().equals(order.status())) {
            throw orderStatusConflict(order.status(), "ship");
        }

        List<LockedOrderLine> orderLines = orderMapper.lockOrderLines(orderId);
        List<AllocationStock> allocations = orderMapper.lockPickedAllocations(orderId);
        validatePickedAllocations(orderLines, allocations);

        String shipmentNo = documentNumberService.next("SHP");
        try {
            mapper.insertShipment(
                    shipmentNo,
                    orderId,
                    carrier,
                    trackingNo,
                    actorId
            );
        } catch (DataIntegrityViolationException exception) {
            throw BusinessException.conflict(
                    "SHIPMENT_TRACKING_DUPLICATE",
                    "The tracking number is already used by another shipment"
            );
        }

        for (AllocationStock allocation : allocations) {
            inventoryService.shipReservation(
                    allocation.stockId(),
                    allocation.allocatedQty(),
                    shipmentNo,
                    actorId
            );
            orderMapper.markAllocationShipped(allocation.allocationId());
            orderMapper.updateShippedQty(
                    orderId,
                    allocation.orderLineId(),
                    actorId
            );
        }
        orderMapper.updateStatus(
                orderId,
                OrderStatus.SHIPPED.name(),
                actorId
        );
        outboxService.append(
                "order.shipped",
                "ORDER",
                order.orderNo(),
                Map.of(
                        "orderId", Long.toString(orderId),
                        "orderNo", order.orderNo(),
                        "shipmentNo", shipmentNo,
                        "carrier", carrier,
                        "trackingNo", trackingNo,
                        "status", OrderStatus.SHIPPED.name()
                )
        );

        return mapper.findShipmentByOrder(orderId)
                .orElseThrow(() -> BusinessException.notFound(
                        "SHIPMENT_NOT_FOUND",
                        "Shipment was not created"
                ));
    }

    public void createPickTask(
            long orderId,
            long orderLineId,
            long allocationId,
            long skuId,
            long locationId,
            long expectedQty,
            long actorId
    ) {
        mapper.insertPickTask(
                documentNumberService.next("PK"),
                orderId,
                orderLineId,
                allocationId,
                skuId,
                locationId,
                expectedQty,
                actorId
        );
    }

    private LockedTask lockTask(long taskId) {
        return mapper.lockTask(taskId)
                .orElseThrow(() -> BusinessException.notFound(
                        "PICK_TASK_NOT_FOUND",
                        "Pick task does not exist"
                ));
    }

    private LockedOrder lockOrder(long orderId) {
        return orderMapper.lockOrder(orderId)
                .orElseThrow(() -> BusinessException.notFound(
                        "ORDER_NOT_FOUND",
                        "Order does not exist"
                ));
    }

    private PickTaskView taskView(long taskId) {
        return mapper.findPickTaskById(taskId)
                .orElseThrow(() -> BusinessException.notFound(
                        "PICK_TASK_NOT_FOUND",
                        "Pick task does not exist"
                ));
    }

    private void validatePickedAllocations(
            List<LockedOrderLine> orderLines,
            List<AllocationStock> allocations
    ) {
        if (allocations.isEmpty()) {
            throw BusinessException.conflict(
                    "SHIPMENT_ALLOCATION_MISSING",
                    "No picked allocations are available for shipment"
            );
        }

        Map<Long, Long> pickedByLine = new HashMap<>();
        for (AllocationStock allocation : allocations) {
            if (allocation.pickedQty() != allocation.allocatedQty()) {
                throw BusinessException.conflict(
                        "SHIPMENT_PICK_INCOMPLETE",
                        "Every allocation must be fully picked before shipment"
                );
            }
            pickedByLine.merge(
                    allocation.orderLineId(),
                    allocation.pickedQty(),
                    Math::addExact
            );
        }

        for (LockedOrderLine line : orderLines) {
            if (pickedByLine.getOrDefault(line.id(), 0L) != line.orderedQty()) {
                throw BusinessException.conflict(
                        "SHIPMENT_PICK_INCOMPLETE",
                        "Every order line must be fully picked before shipment"
                );
            }
        }
    }

    private BusinessException taskStatusConflict(String status, String action) {
        return BusinessException.conflict(
                "PICK_TASK_STATUS_CONFLICT",
                "Cannot " + action + " pick task in status " + status
        );
    }

    private BusinessException orderStatusConflict(String status, String action) {
        return BusinessException.conflict(
                "ORDER_STATUS_CONFLICT",
                "Cannot " + action + " order in status " + status
        );
    }

    private int offset(int page, int pageSize) {
        return (page - 1) * pageSize;
    }
}
