package com.flownex.procurement.infrastructure;

import com.flownex.procurement.domain.ProcurementViews.PurchaseOrderHeader;
import com.flownex.procurement.domain.ProcurementViews.PurchaseOrderLine;
import com.flownex.procurement.domain.ProcurementViews.PurchaseOrderSummary;
import com.flownex.procurement.domain.ProcurementViews.PurchaseReceipt;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Mapper
public interface ProcurementMapper {

    record LockedOrder(
            long id,
            long supplierId,
            long warehouseId,
            String status
    ) {
    }

    record LockedLine(
            long id,
            long skuId,
            long orderedQty,
            long receivedQty
    ) {
    }

    record QuantityTotals(
            long orderedQty,
            long receivedQty
    ) {
    }

    @Select("""
            <script>
            select purchase_order.id::text as id,
                   purchase_order.order_no as orderNo,
                   supplier.name as supplierName,
                   warehouse.name as warehouseName,
                   purchase_order.status,
                   coalesce(sum(line.unit_price * line.ordered_qty), 0) as totalAmount,
                   count(line.id) as lineCount,
                   to_char(purchase_order.created_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as createdAt
              from pur_order purchase_order
              join md_supplier supplier on supplier.id = purchase_order.supplier_id
              join md_warehouse warehouse on warehouse.id = purchase_order.warehouse_id
              left join pur_order_line line on line.purchase_order_id = purchase_order.id
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (lower(purchase_order.order_no) like concat('%', lower(#{keyword}), '%')
                    or lower(supplier.name) like concat('%', lower(#{keyword}), '%'))
            </if>
            <if test="status != null and status != ''">
               and purchase_order.status = #{status}
            </if>
             group by purchase_order.id, supplier.name, warehouse.name
             order by purchase_order.created_at desc, purchase_order.id desc
             limit #{limit} offset #{offset}
            </script>
            """)
    List<PurchaseOrderSummary> findPurchaseOrders(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("""
            <script>
            select count(*)
              from pur_order purchase_order
              join md_supplier supplier on supplier.id = purchase_order.supplier_id
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (lower(purchase_order.order_no) like concat('%', lower(#{keyword}), '%')
                    or lower(supplier.name) like concat('%', lower(#{keyword}), '%'))
            </if>
            <if test="status != null and status != ''">
               and purchase_order.status = #{status}
            </if>
            </script>
            """)
    long countPurchaseOrders(
            @Param("keyword") String keyword,
            @Param("status") String status
    );

    @Select("""
            select purchase_order.id::text as id,
                   purchase_order.order_no as orderNo,
                   purchase_order.supplier_id::text as supplierId,
                   supplier.name as supplierName,
                   purchase_order.warehouse_id::text as warehouseId,
                   warehouse.name as warehouseName,
                   purchase_order.status,
                   purchase_order.rejection_reason as rejectionReason,
                   coalesce((select sum(line.unit_price * line.ordered_qty)
                               from pur_order_line line
                              where line.purchase_order_id = purchase_order.id), 0) as totalAmount,
                   to_char(purchase_order.submitted_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as submittedAt,
                   to_char(purchase_order.approved_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as approvedAt,
                   to_char(purchase_order.created_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as createdAt
              from pur_order purchase_order
              join md_supplier supplier on supplier.id = purchase_order.supplier_id
              join md_warehouse warehouse on warehouse.id = purchase_order.warehouse_id
             where purchase_order.id = #{id}
            """)
    Optional<PurchaseOrderHeader> findPurchaseOrderHeader(@Param("id") long id);

    @Select("""
            select line.id::text as id,
                   line.sku_id::text as skuId,
                   sku.code as skuCode,
                   sku.name as skuName,
                   line.ordered_qty as orderedQty,
                   line.received_qty as receivedQty,
                   line.unit_price as unitPrice
              from pur_order_line line
              join md_sku sku on sku.id = line.sku_id
             where line.purchase_order_id = #{orderId}
             order by line.id
            """)
    List<PurchaseOrderLine> findPurchaseOrderLines(@Param("orderId") long orderId);

    @Select("""
            select receipt.id::text as id,
                   receipt.receipt_no as receiptNo,
                   to_char(receipt.received_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as receivedAt,
                   coalesce(sum(line.received_qty), 0) as totalQty
              from pur_receipt receipt
              left join pur_receipt_line line on line.receipt_id = receipt.id
             where receipt.purchase_order_id = #{orderId}
             group by receipt.id
             order by receipt.received_at desc, receipt.id desc
            """)
    List<PurchaseReceipt> findPurchaseReceipts(@Param("orderId") long orderId);

    @Select("""
            select id,
                   supplier_id as supplierId,
                   warehouse_id as warehouseId,
                   status
              from pur_order
             where id = #{id}
             for update
            """)
    Optional<LockedOrder> lockOrder(@Param("id") long id);

    @Select("""
            select id,
                   sku_id as skuId,
                   ordered_qty as orderedQty,
                   received_qty as receivedQty
              from pur_order_line
             where id = #{lineId}
               and purchase_order_id = #{orderId}
             for update
            """)
    Optional<LockedLine> lockLine(
            @Param("orderId") long orderId,
            @Param("lineId") long lineId
    );

    @Insert("""
            insert into pur_order (
                order_no, org_id, supplier_id, warehouse_id, status,
                created_by, updated_by
            )
            values (
                #{orderNo}, #{orgId}, #{supplierId}, #{warehouseId}, 'DRAFT',
                #{actorId}, #{actorId}
            )
            """)
    void insertPurchaseOrder(
            @Param("orderNo") String orderNo,
            @Param("orgId") long orgId,
            @Param("supplierId") long supplierId,
            @Param("warehouseId") long warehouseId,
            @Param("actorId") long actorId
    );

    @Select("select id from pur_order where order_no = #{orderNo}")
    long findPurchaseOrderId(@Param("orderNo") String orderNo);

    @Insert("""
            insert into pur_order_line (
                purchase_order_id, sku_id, ordered_qty, unit_price,
                created_by, updated_by
            )
            values (
                #{orderId}, #{skuId}, #{orderedQty}, #{unitPrice},
                #{actorId}, #{actorId}
            )
            """)
    void insertPurchaseOrderLine(
            @Param("orderId") long orderId,
            @Param("skuId") long skuId,
            @Param("orderedQty") long orderedQty,
            @Param("unitPrice") BigDecimal unitPrice,
            @Param("actorId") long actorId
    );

    @Update("""
            update pur_order
               set status = 'PENDING_APPROVAL',
                   submitted_by = #{actorId},
                   submitted_at = now(),
                   updated_at = now(),
                   updated_by = #{actorId},
                   version = version + 1
             where id = #{id}
            """)
    void markSubmitted(@Param("id") long id, @Param("actorId") long actorId);

    @Update("""
            update pur_order
               set status = 'DRAFT',
                   submitted_by = null,
                   submitted_at = null,
                   updated_at = now(),
                   updated_by = #{actorId},
                   version = version + 1
             where id = #{id}
            """)
    void markDraft(@Param("id") long id, @Param("actorId") long actorId);

    @Update("""
            update pur_order
               set status = 'APPROVED',
                   approved_by = #{actorId},
                   approved_at = now(),
                   rejection_reason = null,
                   updated_at = now(),
                   updated_by = #{actorId},
                   version = version + 1
             where id = #{id}
            """)
    void markApproved(@Param("id") long id, @Param("actorId") long actorId);

    @Update("""
            update pur_order
               set status = 'REJECTED',
                   approved_by = #{actorId},
                   approved_at = now(),
                   rejection_reason = #{reason},
                   updated_at = now(),
                   updated_by = #{actorId},
                   version = version + 1
             where id = #{id}
            """)
    void markRejected(
            @Param("id") long id,
            @Param("reason") String reason,
            @Param("actorId") long actorId
    );

    @Update("""
            update pur_order
               set status = 'CANCELLED',
                   updated_at = now(),
                   updated_by = #{actorId},
                   version = version + 1
             where id = #{id}
            """)
    void markCancelled(@Param("id") long id, @Param("actorId") long actorId);

    @Update("""
            update pur_order
               set status = #{status},
                   updated_at = now(),
                   updated_by = #{actorId},
                   version = version + 1
             where id = #{id}
            """)
    void updateStatus(
            @Param("id") long id,
            @Param("status") String status,
            @Param("actorId") long actorId
    );

    @Insert("""
            insert into pur_receipt (
                receipt_no, purchase_order_id, warehouse_id, status,
                received_by, received_at, created_by, updated_by
            )
            values (
                #{receiptNo}, #{orderId}, #{warehouseId}, 'RECEIVED',
                #{actorId}, now(), #{actorId}, #{actorId}
            )
            """)
    void insertReceipt(
            @Param("receiptNo") String receiptNo,
            @Param("orderId") long orderId,
            @Param("warehouseId") long warehouseId,
            @Param("actorId") long actorId
    );

    @Select("select id from pur_receipt where receipt_no = #{receiptNo}")
    long findReceiptId(@Param("receiptNo") String receiptNo);

    @Insert("""
            insert into pur_receipt_line (
                receipt_id, purchase_order_line_id, sku_id,
                received_qty, target_location_id, created_by
            )
            values (
                #{receiptId}, #{orderLineId}, #{skuId},
                #{receivedQty}, #{targetLocationId}, #{actorId}
            )
            """)
    void insertReceiptLine(
            @Param("receiptId") long receiptId,
            @Param("orderLineId") long orderLineId,
            @Param("skuId") long skuId,
            @Param("receivedQty") long receivedQty,
            @Param("targetLocationId") long targetLocationId,
            @Param("actorId") long actorId
    );

    @Update("""
            update pur_order_line
               set received_qty = #{receivedQty},
                   updated_at = now(),
                   updated_by = #{actorId}
             where id = #{lineId}
            """)
    void updateReceivedQty(
            @Param("lineId") long lineId,
            @Param("receivedQty") long receivedQty,
            @Param("actorId") long actorId
    );

    @Select("""
            select coalesce(sum(ordered_qty), 0) as orderedQty,
                   coalesce(sum(received_qty), 0) as receivedQty
              from pur_order_line
             where purchase_order_id = #{orderId}
            """)
    QuantityTotals findQuantityTotals(@Param("orderId") long orderId);
}
