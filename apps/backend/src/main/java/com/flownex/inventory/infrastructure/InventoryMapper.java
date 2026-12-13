package com.flownex.inventory.infrastructure;

import com.flownex.inventory.domain.InventoryViews.AdjustmentView;
import com.flownex.inventory.domain.InventoryViews.LedgerView;
import com.flownex.inventory.domain.InventoryViews.StockView;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Optional;

@Mapper
public interface InventoryMapper {

    record LockedStock(
            long id,
            long locationId,
            long onHandQty,
            long allocatedQty
    ) {
    }

    record AvailableStock(
            long id,
            long locationId,
            long availableQty
    ) {
    }

    record StockIdentity(
            long skuId,
            long warehouseId
    ) {
    }

    @Select("""
            <script>
            select stock.id::text as id,
                   stock.sku_id::text as skuId,
                   sku.code as skuCode,
                   sku.name as skuName,
                   stock.warehouse_id::text as warehouseId,
                   warehouse.name as warehouseName,
                   stock.location_id::text as locationId,
                   location.code as locationCode,
                   stock.on_hand_qty as onHandQty,
                   stock.allocated_qty as allocatedQty,
                   stock.on_hand_qty - stock.allocated_qty as availableQty
              from inv_stock stock
              join md_sku sku on sku.id = stock.sku_id
              join md_warehouse warehouse on warehouse.id = stock.warehouse_id
              join md_location location on location.id = stock.location_id
             where stock.on_hand_qty > 0
            <if test="skuId != null">
               and stock.sku_id = #{skuId}
            </if>
            <if test="warehouseId != null">
               and stock.warehouse_id = #{warehouseId}
            </if>
            <if test="locationId != null">
               and stock.location_id = #{locationId}
            </if>
             order by warehouse.code, location.code, sku.code
             limit #{limit} offset #{offset}
            </script>
            """)
    List<StockView> findStocks(
            @Param("skuId") Long skuId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("""
            <script>
            select count(*)
              from inv_stock stock
             where stock.on_hand_qty > 0
            <if test="skuId != null">
               and stock.sku_id = #{skuId}
            </if>
            <if test="warehouseId != null">
               and stock.warehouse_id = #{warehouseId}
            </if>
            <if test="locationId != null">
               and stock.location_id = #{locationId}
            </if>
            </script>
            """)
    long countStocks(
            @Param("skuId") Long skuId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId
    );

    @Select("""
            <script>
            select ledger.id::text as id,
                   ledger.ledger_type as ledgerType,
                   sku.code as skuCode,
                   sku.name as skuName,
                   warehouse.name as warehouseName,
                   location.code as locationCode,
                   ledger.quantity_delta as quantityDelta,
                   ledger.before_on_hand_qty as beforeOnHandQty,
                   ledger.after_on_hand_qty as afterOnHandQty,
                   ledger.source_doc_type as sourceDocType,
                   ledger.source_doc_no as sourceDocNo,
                   coalesce(user_account.display_name, 'System') as operatorName,
                   to_char(ledger.created_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as createdAt
              from inv_ledger ledger
              join md_sku sku on sku.id = ledger.sku_id
              join md_warehouse warehouse on warehouse.id = ledger.warehouse_id
              join md_location location on location.id = ledger.location_id
              left join sys_user user_account on user_account.id = ledger.operator_id
             where 1 = 1
            <if test="skuId != null">
               and ledger.sku_id = #{skuId}
            </if>
            <if test="warehouseId != null">
               and ledger.warehouse_id = #{warehouseId}
            </if>
            <if test="locationId != null">
               and ledger.location_id = #{locationId}
            </if>
            <if test="ledgerType != null and ledgerType != ''">
               and ledger.ledger_type = #{ledgerType}
            </if>
             order by ledger.created_at desc, ledger.id desc
             limit #{limit} offset #{offset}
            </script>
            """)
    List<LedgerView> findLedger(
            @Param("skuId") Long skuId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("ledgerType") String ledgerType,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("""
            <script>
            select count(*)
              from inv_ledger
             where 1 = 1
            <if test="skuId != null">
               and sku_id = #{skuId}
            </if>
            <if test="warehouseId != null">
               and warehouse_id = #{warehouseId}
            </if>
            <if test="locationId != null">
               and location_id = #{locationId}
            </if>
            <if test="ledgerType != null and ledgerType != ''">
               and ledger_type = #{ledgerType}
            </if>
            </script>
            """)
    long countLedger(
            @Param("skuId") Long skuId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("ledgerType") String ledgerType
    );

    @Insert("""
            insert into inv_stock (
                sku_id, warehouse_id, location_id, on_hand_qty, allocated_qty,
                created_by, updated_by
            )
            values (#{skuId}, #{warehouseId}, #{locationId}, 0, 0, #{actorId}, #{actorId})
            on conflict (sku_id, warehouse_id, location_id) do nothing
            """)
    void ensureStockRow(
            @Param("skuId") long skuId,
            @Param("warehouseId") long warehouseId,
            @Param("locationId") long locationId,
            @Param("actorId") long actorId
    );

    @Select("""
            select id,
                   location_id as locationId,
                   on_hand_qty as onHandQty,
                   allocated_qty as allocatedQty
              from inv_stock
             where sku_id = #{skuId}
               and warehouse_id = #{warehouseId}
               and location_id = #{locationId}
             for update
            """)
    Optional<LockedStock> lockStock(
            @Param("skuId") long skuId,
            @Param("warehouseId") long warehouseId,
            @Param("locationId") long locationId
    );

    @Select("""
            select stock.id,
                   stock.location_id as locationId,
                   stock.on_hand_qty - stock.allocated_qty as availableQty
              from inv_stock stock
              join md_location location on location.id = stock.location_id
             where stock.warehouse_id = #{warehouseId}
               and stock.sku_id = #{skuId}
               and stock.on_hand_qty > stock.allocated_qty
               and location.status = 'ACTIVE'
             order by location.code, location.id
             for update of stock
            """)
    List<AvailableStock> lockAvailableStocks(
            @Param("warehouseId") long warehouseId,
            @Param("skuId") long skuId
    );

    @Select("""
            select id,
                   location_id as locationId,
                   on_hand_qty as onHandQty,
                   allocated_qty as allocatedQty
              from inv_stock
             where id = #{stockId}
             for update
            """)
    Optional<LockedStock> lockStockById(@Param("stockId") long stockId);

    @Select("""
            select sku_id as skuId, warehouse_id as warehouseId
              from inv_stock
             where id = #{stockId}
            """)
    Optional<StockIdentity> findStockIdentity(@Param("stockId") long stockId);

    @Update("""
            update inv_stock
               set on_hand_qty = #{onHandQty},
                   allocated_qty = #{allocatedQty},
                   version = version + 1,
                   updated_at = now(),
                   updated_by = #{actorId}
             where id = #{id}
            """)
    void updateStock(
            @Param("id") long id,
            @Param("onHandQty") long onHandQty,
            @Param("allocatedQty") long allocatedQty,
            @Param("actorId") long actorId
    );

    @Insert("""
            insert into inv_ledger (
                ledger_type, sku_id, warehouse_id, location_id,
                quantity_delta, before_on_hand_qty, after_on_hand_qty,
                source_doc_type, source_doc_no, operator_id, created_by
            )
            values (
                #{ledgerType}, #{skuId}, #{warehouseId}, #{locationId},
                #{quantityDelta}, #{beforeOnHandQty}, #{afterOnHandQty},
                #{sourceDocType}, #{sourceDocNo}, #{actorId}, #{actorId}
            )
            """)
    void insertLedger(
            @Param("ledgerType") String ledgerType,
            @Param("skuId") long skuId,
            @Param("warehouseId") long warehouseId,
            @Param("locationId") long locationId,
            @Param("quantityDelta") long quantityDelta,
            @Param("beforeOnHandQty") long beforeOnHandQty,
            @Param("afterOnHandQty") long afterOnHandQty,
            @Param("sourceDocType") String sourceDocType,
            @Param("sourceDocNo") String sourceDocNo,
            @Param("actorId") long actorId
    );

    @Insert("""
            insert into inv_adjustment (
                adjustment_no, reason, status, operator_id, created_by, updated_by
            )
            values (#{adjustmentNo}, #{reason}, 'POSTED', #{actorId}, #{actorId}, #{actorId})
            """)
    void insertAdjustment(
            @Param("adjustmentNo") String adjustmentNo,
            @Param("reason") String reason,
            @Param("actorId") long actorId
    );

    @Select("""
            select id from inv_adjustment where adjustment_no = #{adjustmentNo}
            """)
    long findAdjustmentId(@Param("adjustmentNo") String adjustmentNo);

    @Insert("""
            insert into inv_adjustment_line (
                adjustment_id, sku_id, warehouse_id, location_id,
                adjustment_qty, created_by
            )
            values (
                #{adjustmentId}, #{skuId}, #{warehouseId}, #{locationId},
                #{adjustmentQty}, #{actorId}
            )
            """)
    void insertAdjustmentLine(
            @Param("adjustmentId") long adjustmentId,
            @Param("skuId") long skuId,
            @Param("warehouseId") long warehouseId,
            @Param("locationId") long locationId,
            @Param("adjustmentQty") long adjustmentQty,
            @Param("actorId") long actorId
    );

    @Select("""
            select adjustment.id::text as id,
                   adjustment.adjustment_no as adjustmentNo,
                   adjustment.reason,
                   adjustment.status,
                   count(line.id) as lineCount,
                   to_char(adjustment.created_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as createdAt
              from inv_adjustment adjustment
              left join inv_adjustment_line line on line.adjustment_id = adjustment.id
             where adjustment.id = #{id}
             group by adjustment.id
            """)
    Optional<AdjustmentView> findAdjustment(@Param("id") long id);

    @Select("""
            select adjustment.id::text as id,
                   adjustment.adjustment_no as adjustmentNo,
                   adjustment.reason,
                   adjustment.status,
                   count(line.id) as lineCount,
                   to_char(adjustment.created_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as createdAt
              from inv_adjustment adjustment
              left join inv_adjustment_line line on line.adjustment_id = adjustment.id
             group by adjustment.id
             order by adjustment.created_at desc, adjustment.id desc
             limit #{limit} offset #{offset}
            """)
    List<AdjustmentView> findAdjustments(
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("select count(*) from inv_adjustment")
    long countAdjustments();
}
