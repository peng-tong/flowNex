package com.flownex.order.infrastructure;

import com.flownex.order.domain.OrderViews.AllocationView;
import com.flownex.order.domain.OrderViews.OrderDetail;
import com.flownex.order.domain.OrderViews.OrderHeader;
import com.flownex.order.domain.OrderViews.OrderLineView;
import com.flownex.order.domain.OrderViews.OrderSummary;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Mapper
public interface OrderMapper {

    record LockedOrder(
            long id,
            String orderNo,
            String status
    ) {
    }

    record LockedOrderLine(
            long id,
            long skuId,
            long orderedQty,
            long allocatedQty,
            long shippedQty
    ) {
    }

    record AllocationStock(
            long allocationId,
            long orderLineId,
            long skuId,
            long warehouseId,
            long locationId,
            long stockId,
            long allocatedQty,
            long pickedQty
    ) {
    }

    @Select("""
            <script>
            select order_header.id::text as id,
                   order_header.order_no as orderNo,
                   order_header.channel_code as channelCode,
                   order_header.external_order_no as externalOrderNo,
                   order_header.status,
                   order_header.source_type as sourceType,
                   order_header.recipient_name as recipientName,
                   count(line.id) as lineCount,
                   coalesce(sum(line.ordered_qty), 0) as totalQty,
                   coalesce(sum(line.unit_price * line.ordered_qty), 0) as totalAmount,
                   to_char(order_header.created_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as createdAt
              from oms_order order_header
              left join oms_order_line line on line.order_id = order_header.id
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (
                    lower(order_header.order_no) like concat('%', lower(#{keyword}), '%')
                    or lower(order_header.external_order_no) like concat('%', lower(#{keyword}), '%')
                    or lower(order_header.recipient_name) like concat('%', lower(#{keyword}), '%')
               )
            </if>
            <if test="status != null and status != ''">
               and order_header.status = #{status}
            </if>
            <if test="channelCode != null and channelCode != ''">
               and order_header.channel_code = #{channelCode}
            </if>
             group by order_header.id
             order by order_header.created_at desc, order_header.id desc
             limit #{limit} offset #{offset}
            </script>
            """)
    List<OrderSummary> findOrders(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("channelCode") String channelCode,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("""
            <script>
            select count(*)
              from oms_order order_header
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (
                    lower(order_header.order_no) like concat('%', lower(#{keyword}), '%')
                    or lower(order_header.external_order_no) like concat('%', lower(#{keyword}), '%')
                    or lower(order_header.recipient_name) like concat('%', lower(#{keyword}), '%')
               )
            </if>
            <if test="status != null and status != ''">
               and order_header.status = #{status}
            </if>
            <if test="channelCode != null and channelCode != ''">
               and order_header.channel_code = #{channelCode}
            </if>
            </script>
            """)
    long countOrders(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("channelCode") String channelCode
    );

    @Select("""
            select order_header.id::text as id,
                   order_header.order_no as orderNo,
                   order_header.channel_code as channelCode,
                   order_header.external_order_no as externalOrderNo,
                   order_header.status,
                   order_header.source_type as sourceType,
                   order_header.recipient_name as recipientName,
                   order_header.recipient_phone as recipientPhone,
                   order_header.shipping_address as shippingAddress,
                   order_header.remark,
                   coalesce((select sum(line.unit_price * line.ordered_qty)
                               from oms_order_line line
                              where line.order_id = order_header.id), 0) as totalAmount,
                   to_char(order_header.created_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as createdAt
              from oms_order order_header
             where order_header.id = #{id}
            """)
    Optional<OrderHeader> findOrderHeader(@Param("id") long id);

    @Select("""
            select line.id::text as id,
                   line.sku_id::text as skuId,
                   sku.code as skuCode,
                   sku.name as skuName,
                   line.ordered_qty as orderedQty,
                   line.allocated_qty as allocatedQty,
                   line.shipped_qty as shippedQty,
                   line.unit_price as unitPrice
              from oms_order_line line
              join md_sku sku on sku.id = line.sku_id
             where line.order_id = #{orderId}
             order by line.id
            """)
    List<OrderLineView> findOrderLines(@Param("orderId") long orderId);

    @Select("""
            select allocation.id::text as id,
                   allocation.order_line_id::text as orderLineId,
                   stock.id::text as stockId,
                   sku.code as skuCode,
                   sku.name as skuName,
                   warehouse.name as warehouseName,
                   location.code as locationCode,
                   allocation.allocated_qty as allocatedQty,
                   allocation.picked_qty as pickedQty,
                   allocation.status
              from ff_allocation allocation
              join inv_stock stock
                on stock.sku_id = allocation.sku_id
               and stock.warehouse_id = allocation.warehouse_id
               and stock.location_id = allocation.location_id
              join md_sku sku on sku.id = allocation.sku_id
              join md_warehouse warehouse on warehouse.id = allocation.warehouse_id
              join md_location location on location.id = allocation.location_id
             where allocation.order_id = #{orderId}
             order by allocation.id
            """)
    List<AllocationView> findAllocations(@Param("orderId") long orderId);

    @Select("""
            select id, order_no as orderNo, status
              from oms_order
             where id = #{id}
             for update
            """)
    Optional<LockedOrder> lockOrder(@Param("id") long id);

    @Select("""
            select id,
                   sku_id as skuId,
                   ordered_qty as orderedQty,
                   allocated_qty as allocatedQty,
                   shipped_qty as shippedQty
              from oms_order_line
             where order_id = #{orderId}
             order by id
             for update
            """)
    List<LockedOrderLine> lockOrderLines(@Param("orderId") long orderId);

    @Select("""
            select count(*)
              from oms_order
             where channel_code = #{channelCode}
               and external_order_no = #{externalOrderNo}
            """)
    int countByChannelExternal(
            @Param("channelCode") String channelCode,
            @Param("externalOrderNo") String externalOrderNo
    );

    @Insert("""
            insert into oms_order (
                order_no, org_id, channel_code, external_order_no, status,
                source_type, recipient_name, recipient_phone, shipping_address, remark,
                created_by, updated_by
            )
            values (
                #{orderNo}, #{orgId}, #{channelCode}, #{externalOrderNo}, 'PENDING_ALLOCATION',
                #{sourceType}, #{recipientName}, #{recipientPhone}, #{shippingAddress}, #{remark},
                #{actorId}, #{actorId}
            )
            """)
    void insertOrder(
            @Param("orderNo") String orderNo,
            @Param("orgId") long orgId,
            @Param("channelCode") String channelCode,
            @Param("externalOrderNo") String externalOrderNo,
            @Param("sourceType") String sourceType,
            @Param("recipientName") String recipientName,
            @Param("recipientPhone") String recipientPhone,
            @Param("shippingAddress") String shippingAddress,
            @Param("remark") String remark,
            @Param("actorId") long actorId
    );

    @Select("select id from oms_order where order_no = #{orderNo}")
    long findOrderId(@Param("orderNo") String orderNo);

    @Insert("""
            insert into oms_order_line (
                order_id, sku_id, ordered_qty, unit_price, created_by, updated_by
            )
            values (
                #{orderId}, #{skuId}, #{orderedQty}, #{unitPrice}, #{actorId}, #{actorId}
            )
            """)
    void insertOrderLine(
            @Param("orderId") long orderId,
            @Param("skuId") long skuId,
            @Param("orderedQty") long orderedQty,
            @Param("unitPrice") BigDecimal unitPrice,
            @Param("actorId") long actorId
    );

    @Select("""
            select allocation.id,
                   allocation.order_line_id as orderLineId,
                   allocation.sku_id as skuId,
                   allocation.warehouse_id as warehouseId,
                   allocation.location_id as locationId,
                   stock.id as stockId,
                   allocation.allocated_qty as allocatedQty,
                   allocation.picked_qty as pickedQty
              from ff_allocation allocation
              join inv_stock stock
                on stock.sku_id = allocation.sku_id
               and stock.warehouse_id = allocation.warehouse_id
               and stock.location_id = allocation.location_id
             where allocation.order_id = #{orderId}
               and allocation.status = 'ALLOCATED'
             order by allocation.id
             for update of allocation
            """)
    List<AllocationStock> lockAllocatedStocks(@Param("orderId") long orderId);

    @Select("""
            select allocation.id,
                   allocation.order_line_id as orderLineId,
                   allocation.sku_id as skuId,
                   allocation.warehouse_id as warehouseId,
                   allocation.location_id as locationId,
                   stock.id as stockId,
                   allocation.allocated_qty as allocatedQty,
                   allocation.picked_qty as pickedQty
              from ff_allocation allocation
              join inv_stock stock
                on stock.sku_id = allocation.sku_id
               and stock.warehouse_id = allocation.warehouse_id
               and stock.location_id = allocation.location_id
             where allocation.order_id = #{orderId}
               and allocation.status = 'PICKED'
             order by allocation.id
             for update of allocation
            """)
    List<AllocationStock> lockPickedAllocations(@Param("orderId") long orderId);

    @Update("""
            update oms_order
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

    @Update("""
            update oms_order_line
               set allocated_qty = #{allocatedQty},
                   updated_at = now(),
                   updated_by = #{actorId}
             where id = #{lineId}
            """)
    void updateAllocatedQty(
            @Param("lineId") long lineId,
            @Param("allocatedQty") long allocatedQty,
            @Param("actorId") long actorId
    );

    @Insert("""
            insert into ff_allocation (
                order_id, order_line_id, sku_id, warehouse_id, location_id,
                allocated_qty, picked_qty, status, created_by
            )
            values (
                #{orderId}, #{orderLineId}, #{skuId}, #{warehouseId}, #{locationId},
                #{allocatedQty}, 0, 'ALLOCATED', #{actorId}
            )
            """)
    void insertAllocation(
            @Param("orderId") long orderId,
            @Param("orderLineId") long orderLineId,
            @Param("skuId") long skuId,
            @Param("warehouseId") long warehouseId,
            @Param("locationId") long locationId,
            @Param("allocatedQty") long allocatedQty,
            @Param("actorId") long actorId
    );

    @Select("""
            select id
              from ff_allocation
             where order_line_id = #{orderLineId}
               and location_id = #{locationId}
             order by id desc
             limit 1
            """)
    long findLatestAllocationId(
            @Param("orderLineId") long orderLineId,
            @Param("locationId") long locationId
    );

    @Update("""
            update ff_allocation
               set status = 'RELEASED',
                   updated_at = now()
             where id = #{allocationId}
            """)
    void markAllocationReleased(@Param("allocationId") long allocationId);

    @Update("""
            update ff_pick_task
               set status = 'CANCELLED',
                   updated_at = now()
             where allocation_id = #{allocationId}
            """)
    void markPickTaskCancelled(@Param("allocationId") long allocationId);

    @Update("""
            update ff_allocation
               set status = 'SHIPPED',
                   updated_at = now()
             where id = #{allocationId}
            """)
    void markAllocationShipped(@Param("allocationId") long allocationId);

    @Update("""
            update oms_order_line
               set shipped_qty = allocated_qty,
                   updated_at = now(),
                   updated_by = #{actorId}
             where order_id = #{orderId}
               and id = #{lineId}
            """)
    void updateShippedQty(
            @Param("orderId") long orderId,
            @Param("lineId") long lineId,
            @Param("actorId") long actorId
    );
}
