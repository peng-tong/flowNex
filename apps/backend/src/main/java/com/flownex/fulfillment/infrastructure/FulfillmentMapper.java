package com.flownex.fulfillment.infrastructure;

import com.flownex.fulfillment.domain.FulfillmentViews.PickTaskView;
import com.flownex.fulfillment.domain.FulfillmentViews.ShipmentView;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Optional;

@Mapper
public interface FulfillmentMapper {

    record LockedTask(
            long id,
            long orderId,
            long orderLineId,
            long allocationId,
            long expectedQty,
            long pickedQty,
            String status
    ) {
    }

    @Select("""
            <script>
            select task.id::text as id,
                   task.task_no as taskNo,
                   task.order_id::text as orderId,
                   order_header.order_no as orderNo,
                   task.order_line_id::text as orderLineId,
                   sku.code as skuCode,
                   sku.name as skuName,
                   warehouse.name as warehouseName,
                   location.code as locationCode,
                   task.expected_qty as expectedQty,
                   task.picked_qty as pickedQty,
                   task.status,
                   to_char(task.created_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as createdAt
              from ff_pick_task task
              join oms_order order_header on order_header.id = task.order_id
              join md_sku sku on sku.id = task.sku_id
              join md_location location on location.id = task.location_id
              join md_warehouse warehouse on warehouse.id = location.warehouse_id
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (
                    lower(task.task_no) like concat('%', lower(#{keyword}), '%')
                    or lower(order_header.order_no) like concat('%', lower(#{keyword}), '%')
                    or lower(sku.code) like concat('%', lower(#{keyword}), '%')
               )
            </if>
            <if test="status != null and status != ''">
               and task.status = #{status}
            </if>
             order by task.created_at desc, task.id desc
             limit #{limit} offset #{offset}
            </script>
            """)
    List<PickTaskView> findPickTasks(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("""
            select task.id::text as id,
                   task.task_no as taskNo,
                   task.order_id::text as orderId,
                   order_header.order_no as orderNo,
                   task.order_line_id::text as orderLineId,
                   sku.code as skuCode,
                   sku.name as skuName,
                   warehouse.name as warehouseName,
                   location.code as locationCode,
                   task.expected_qty as expectedQty,
                   task.picked_qty as pickedQty,
                   task.status,
                   to_char(task.created_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as createdAt
              from ff_pick_task task
              join oms_order order_header on order_header.id = task.order_id
              join md_sku sku on sku.id = task.sku_id
              join md_location location on location.id = task.location_id
              join md_warehouse warehouse on warehouse.id = location.warehouse_id
             where task.id = #{id}
            """)
    Optional<PickTaskView> findPickTaskById(@Param("id") long id);

    @Select("""
            <script>
            select count(*)
              from ff_pick_task task
              join oms_order order_header on order_header.id = task.order_id
              join md_sku sku on sku.id = task.sku_id
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (
                    lower(task.task_no) like concat('%', lower(#{keyword}), '%')
                    or lower(order_header.order_no) like concat('%', lower(#{keyword}), '%')
                    or lower(sku.code) like concat('%', lower(#{keyword}), '%')
               )
            </if>
            <if test="status != null and status != ''">
               and task.status = #{status}
            </if>
            </script>
            """)
    long countPickTasks(
            @Param("keyword") String keyword,
            @Param("status") String status
    );

    @Select("""
            select id,
                   order_id as orderId,
                   order_line_id as orderLineId,
                   allocation_id as allocationId,
                   expected_qty as expectedQty,
                   picked_qty as pickedQty,
                   status
              from ff_pick_task
             where id = #{id}
             for update
            """)
    Optional<LockedTask> lockTask(@Param("id") long id);

    @Update("""
            update ff_pick_task
               set status = 'PICKING',
                   updated_at = now()
             where id = #{id}
            """)
    void markTaskPicking(@Param("id") long id);

    @Update("""
            update ff_pick_task
               set picked_qty = #{pickedQty},
                   status = 'PICKED',
                   updated_at = now()
             where id = #{id}
            """)
    void markTaskPicked(
            @Param("id") long id,
            @Param("pickedQty") long pickedQty
    );

    @Update("""
            update ff_allocation
               set picked_qty = #{pickedQty},
                   status = 'PICKED',
                   updated_at = now()
             where id = #{allocationId}
            """)
    void markAllocationPicked(
            @Param("allocationId") long allocationId,
            @Param("pickedQty") long pickedQty
    );

    @Select("""
            select count(*)
              from ff_pick_task
             where order_id = #{orderId}
               and status <> 'PICKED'
               and status <> 'CANCELLED'
            """)
    long countUnfinishedTasks(@Param("orderId") long orderId);

    @Insert("""
            insert into ff_shipment (
                shipment_no, order_id, carrier, tracking_no,
                shipped_by, shipped_at, created_by, updated_by
            )
            values (
                #{shipmentNo}, #{orderId}, #{carrier}, #{trackingNo},
                #{actorId}, now(), #{actorId}, #{actorId}
            )
            """)
    void insertShipment(
            @Param("shipmentNo") String shipmentNo,
            @Param("orderId") long orderId,
            @Param("carrier") String carrier,
            @Param("trackingNo") String trackingNo,
            @Param("actorId") long actorId
    );

    @Select("""
            select shipment.id::text as id,
                   shipment.shipment_no as shipmentNo,
                   shipment.order_id::text as orderId,
                   order_header.order_no as orderNo,
                   shipment.carrier,
                   shipment.tracking_no as trackingNo,
                   coalesce(user_account.display_name, 'System') as shippedBy,
                   to_char(shipment.shipped_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as shippedAt
              from ff_shipment shipment
              join oms_order order_header on order_header.id = shipment.order_id
              left join sys_user user_account on user_account.id = shipment.shipped_by
             where shipment.order_id = #{orderId}
            """)
    Optional<ShipmentView> findShipmentByOrder(@Param("orderId") long orderId);

    @Select("""
            select shipment.id::text as id,
                   shipment.shipment_no as shipmentNo,
                   shipment.order_id::text as orderId,
                   order_header.order_no as orderNo,
                   shipment.carrier,
                   shipment.tracking_no as trackingNo,
                   coalesce(user_account.display_name, 'System') as shippedBy,
                   to_char(shipment.shipped_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as shippedAt
              from ff_shipment shipment
              join oms_order order_header on order_header.id = shipment.order_id
              left join sys_user user_account on user_account.id = shipment.shipped_by
             order by shipment.shipped_at desc, shipment.id desc
             limit #{limit} offset #{offset}
            """)
    List<ShipmentView> findShipments(
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("select count(*) from ff_shipment")
    long countShipments();

    @Insert("""
            insert into ff_pick_task (
                task_no, order_id, order_line_id, allocation_id, sku_id, location_id,
                expected_qty, picked_qty, status, created_by
            )
            values (
                #{taskNo}, #{orderId}, #{orderLineId}, #{allocationId}, #{skuId}, #{locationId},
                #{expectedQty}, 0, 'PENDING', #{actorId}
            )
            """)
    void insertPickTask(
            @Param("taskNo") String taskNo,
            @Param("orderId") long orderId,
            @Param("orderLineId") long orderLineId,
            @Param("allocationId") long allocationId,
            @Param("skuId") long skuId,
            @Param("locationId") long locationId,
            @Param("expectedQty") long expectedQty,
            @Param("actorId") long actorId
    );
}
