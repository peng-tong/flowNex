package com.flownex.masterdata.infrastructure;

import com.flownex.masterdata.domain.MasterDataViews.LocationView;
import com.flownex.masterdata.domain.MasterDataViews.OptionView;
import com.flownex.masterdata.domain.MasterDataViews.OrganizationView;
import com.flownex.masterdata.domain.MasterDataViews.ProductView;
import com.flownex.masterdata.domain.MasterDataViews.SkuView;
import com.flownex.masterdata.domain.MasterDataViews.SupplierView;
import com.flownex.masterdata.domain.MasterDataViews.WarehouseView;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Mapper
public interface MasterDataMapper {

    @Select("""
            select id::text as id, code, name, status
              from md_org
             where status = 'ACTIVE'
             order by id
             limit 1
            """)
    Optional<OrganizationView> findCurrentOrganization();

    @Select("""
            <script>
            select id::text as id,
                   org_id::text as orgId,
                   code,
                   name,
                   status
              from md_warehouse
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (lower(code) like concat('%', lower(#{keyword}), '%')
                    or lower(name) like concat('%', lower(#{keyword}), '%'))
            </if>
            <if test="status != null and status != ''">
               and status = #{status}
            </if>
             order by updated_at desc, id desc
             limit #{limit} offset #{offset}
            </script>
            """)
    List<WarehouseView> findWarehouses(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("""
            <script>
            select count(*) from md_warehouse
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (lower(code) like concat('%', lower(#{keyword}), '%')
                    or lower(name) like concat('%', lower(#{keyword}), '%'))
            </if>
            <if test="status != null and status != ''">
               and status = #{status}
            </if>
            </script>
            """)
    long countWarehouses(@Param("keyword") String keyword, @Param("status") String status);

    @Select("""
            select id::text as id,
                   org_id::text as orgId,
                   code,
                   name,
                   status
              from md_warehouse
             where id = #{id}
            """)
    Optional<WarehouseView> findWarehouse(@Param("id") long id);

    @Select("""
            <script>
            select count(*)
              from md_warehouse
             where org_id = #{orgId}
               and status = 'ACTIVE'
            <if test="excludeId != null">
               and id != #{excludeId}
            </if>
            </script>
            """)
    long countActiveWarehouses(
            @Param("orgId") long orgId,
            @Param("excludeId") Long excludeId
    );

    @Select("""
            select id::text as id,
                   warehouse_id::text as warehouseId,
                   (select name from md_warehouse where id = md_location.warehouse_id) as warehouseName,
                   code,
                   name,
                   status
              from md_location
             where id = #{id}
            """)
    Optional<LocationView> findLocation(@Param("id") long id);

    @Select("""
            <script>
            select location.id::text as id,
                   location.warehouse_id::text as warehouseId,
                   warehouse.name as warehouseName,
                   location.code,
                   location.name,
                   location.status
              from md_location location
              join md_warehouse warehouse on warehouse.id = location.warehouse_id
             where 1 = 1
            <if test="warehouseId != null">
               and location.warehouse_id = #{warehouseId}
            </if>
            <if test="keyword != null and keyword != ''">
               and (lower(location.code) like concat('%', lower(#{keyword}), '%')
                    or lower(location.name) like concat('%', lower(#{keyword}), '%'))
            </if>
            <if test="status != null and status != ''">
               and location.status = #{status}
            </if>
             order by location.updated_at desc, location.id desc
             limit #{limit} offset #{offset}
            </script>
            """)
    List<LocationView> findLocations(
            @Param("warehouseId") Long warehouseId,
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("""
            <script>
            select count(*)
              from md_location
             where 1 = 1
            <if test="warehouseId != null">
               and warehouse_id = #{warehouseId}
            </if>
            <if test="keyword != null and keyword != ''">
               and (lower(code) like concat('%', lower(#{keyword}), '%')
                    or lower(name) like concat('%', lower(#{keyword}), '%'))
            </if>
            <if test="status != null and status != ''">
               and status = #{status}
            </if>
            </script>
            """)
    long countLocations(
            @Param("warehouseId") Long warehouseId,
            @Param("keyword") String keyword,
            @Param("status") String status
    );

    @Select("""
            <script>
            select id::text as id, code, name, status
              from md_product
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (lower(code) like concat('%', lower(#{keyword}), '%')
                    or lower(name) like concat('%', lower(#{keyword}), '%'))
            </if>
            <if test="status != null and status != ''">
               and status = #{status}
            </if>
             order by updated_at desc, id desc
             limit #{limit} offset #{offset}
            </script>
            """)
    List<ProductView> findProducts(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("""
            <script>
            select count(*) from md_product
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (lower(code) like concat('%', lower(#{keyword}), '%')
                    or lower(name) like concat('%', lower(#{keyword}), '%'))
            </if>
            <if test="status != null and status != ''">
               and status = #{status}
            </if>
            </script>
            """)
    long countProducts(@Param("keyword") String keyword, @Param("status") String status);

    @Select("""
            select id::text as id, code, name, status
              from md_product
             where id = #{id}
            """)
    Optional<ProductView> findProduct(@Param("id") long id);

    @Select("""
            <script>
            select sku.id::text as id,
                   sku.product_id::text as productId,
                   product.name as productName,
                   sku.code,
                   sku.name,
                   sku.specification,
                   sku.barcode,
                   sku.unit,
                   sku.status
              from md_sku sku
              join md_product product on product.id = sku.product_id
             where 1 = 1
            <if test="productId != null">
               and sku.product_id = #{productId}
            </if>
            <if test="keyword != null and keyword != ''">
               and (lower(sku.code) like concat('%', lower(#{keyword}), '%')
                    or lower(sku.name) like concat('%', lower(#{keyword}), '%')
                    or lower(coalesce(sku.barcode, '')) like concat('%', lower(#{keyword}), '%'))
            </if>
            <if test="status != null and status != ''">
               and sku.status = #{status}
            </if>
             order by sku.updated_at desc, sku.id desc
             limit #{limit} offset #{offset}
            </script>
            """)
    List<SkuView> findSkus(
            @Param("productId") Long productId,
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("""
            <script>
            select count(*)
              from md_sku
             where 1 = 1
            <if test="productId != null">
               and product_id = #{productId}
            </if>
            <if test="keyword != null and keyword != ''">
               and (lower(code) like concat('%', lower(#{keyword}), '%')
                    or lower(name) like concat('%', lower(#{keyword}), '%')
                    or lower(coalesce(barcode, '')) like concat('%', lower(#{keyword}), '%'))
            </if>
            <if test="status != null and status != ''">
               and status = #{status}
            </if>
            </script>
            """)
    long countSkus(
            @Param("productId") Long productId,
            @Param("keyword") String keyword,
            @Param("status") String status
    );

    @Select("""
            select sku.id::text as id,
                   sku.product_id::text as productId,
                   product.name as productName,
                   sku.code,
                   sku.name,
                   sku.specification,
                   sku.barcode,
                   sku.unit,
                   sku.status
              from md_sku sku
              join md_product product on product.id = sku.product_id
             where sku.id = #{id}
            """)
    Optional<SkuView> findSku(@Param("id") long id);

    @Select("""
            <script>
            select id::text as id,
                   code,
                   name,
                   contact_name as contactName,
                   phone,
                   status
              from md_supplier
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (lower(code) like concat('%', lower(#{keyword}), '%')
                    or lower(name) like concat('%', lower(#{keyword}), '%'))
            </if>
            <if test="status != null and status != ''">
               and status = #{status}
            </if>
             order by updated_at desc, id desc
             limit #{limit} offset #{offset}
            </script>
            """)
    List<SupplierView> findSuppliers(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("""
            <script>
            select count(*) from md_supplier
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (lower(code) like concat('%', lower(#{keyword}), '%')
                    or lower(name) like concat('%', lower(#{keyword}), '%'))
            </if>
            <if test="status != null and status != ''">
               and status = #{status}
            </if>
            </script>
            """)
    long countSuppliers(@Param("keyword") String keyword, @Param("status") String status);

    @Select("""
            select id::text as id,
                   code,
                   name,
                   contact_name as contactName,
                   phone,
                   status
              from md_supplier
             where id = #{id}
            """)
    Optional<SupplierView> findSupplier(@Param("id") long id);

    @Insert("""
            insert into md_warehouse (org_id, code, name, status, created_by, updated_by)
            values (#{orgId}, #{code}, #{name}, #{status}, #{actorId}, #{actorId})
            """)
    void insertWarehouse(
            @Param("orgId") long orgId,
            @Param("code") String code,
            @Param("name") String name,
            @Param("status") String status,
            @Param("actorId") long actorId
    );

    @Update("""
            update md_warehouse
               set code = #{code}, name = #{name}, status = #{status},
                   updated_at = now(), updated_by = #{actorId}
             where id = #{id}
            """)
    void updateWarehouse(
            @Param("id") long id,
            @Param("code") String code,
            @Param("name") String name,
            @Param("status") String status,
            @Param("actorId") long actorId
    );

    @Insert("""
            insert into md_location (warehouse_id, code, name, status, created_by, updated_by)
            values (#{warehouseId}, #{code}, #{name}, #{status}, #{actorId}, #{actorId})
            """)
    void insertLocation(
            @Param("warehouseId") long warehouseId,
            @Param("code") String code,
            @Param("name") String name,
            @Param("status") String status,
            @Param("actorId") long actorId
    );

    @Update("""
            update md_location
               set warehouse_id = #{warehouseId}, code = #{code}, name = #{name}, status = #{status},
                   updated_at = now(), updated_by = #{actorId}
             where id = #{id}
            """)
    void updateLocation(
            @Param("id") long id,
            @Param("warehouseId") long warehouseId,
            @Param("code") String code,
            @Param("name") String name,
            @Param("status") String status,
            @Param("actorId") long actorId
    );

    @Insert("""
            insert into md_product (code, name, status, created_by, updated_by)
            values (#{code}, #{name}, #{status}, #{actorId}, #{actorId})
            """)
    void insertProduct(
            @Param("code") String code,
            @Param("name") String name,
            @Param("status") String status,
            @Param("actorId") long actorId
    );

    @Update("""
            update md_product
               set code = #{code}, name = #{name}, status = #{status},
                   updated_at = now(), updated_by = #{actorId}
             where id = #{id}
            """)
    void updateProduct(
            @Param("id") long id,
            @Param("code") String code,
            @Param("name") String name,
            @Param("status") String status,
            @Param("actorId") long actorId
    );

    @Insert("""
            insert into md_sku (
                product_id, code, name, specification, barcode, unit, status,
                created_by, updated_by
            )
            values (
                #{productId}, #{code}, #{name}, #{specification}, #{barcode}, #{unit}, #{status},
                #{actorId}, #{actorId}
            )
            """)
    void insertSku(
            @Param("productId") long productId,
            @Param("code") String code,
            @Param("name") String name,
            @Param("specification") String specification,
            @Param("barcode") String barcode,
            @Param("unit") String unit,
            @Param("status") String status,
            @Param("actorId") long actorId
    );

    @Update("""
            update md_sku
               set product_id = #{productId},
                   code = #{code},
                   name = #{name},
                   specification = #{specification},
                   barcode = #{barcode},
                   unit = #{unit},
                   status = #{status},
                   updated_at = now(),
                   updated_by = #{actorId}
             where id = #{id}
            """)
    void updateSku(
            @Param("id") long id,
            @Param("productId") long productId,
            @Param("code") String code,
            @Param("name") String name,
            @Param("specification") String specification,
            @Param("barcode") String barcode,
            @Param("unit") String unit,
            @Param("status") String status,
            @Param("actorId") long actorId
    );

    @Insert("""
            insert into md_supplier (
                code, name, contact_name, phone, status, created_by, updated_by
            )
            values (
                #{code}, #{name}, #{contactName}, #{phone}, #{status}, #{actorId}, #{actorId}
            )
            """)
    void insertSupplier(
            @Param("code") String code,
            @Param("name") String name,
            @Param("contactName") String contactName,
            @Param("phone") String phone,
            @Param("status") String status,
            @Param("actorId") long actorId
    );

    @Update("""
            update md_supplier
               set code = #{code},
                   name = #{name},
                   contact_name = #{contactName},
                   phone = #{phone},
                   status = #{status},
                   updated_at = now(),
                   updated_by = #{actorId}
             where id = #{id}
            """)
    void updateSupplier(
            @Param("id") long id,
            @Param("code") String code,
            @Param("name") String name,
            @Param("contactName") String contactName,
            @Param("phone") String phone,
            @Param("status") String status,
            @Param("actorId") long actorId
    );

    @Select("""
            select id::text as id, code, name, null as detail, null as warehouseId
              from md_warehouse
             where status = 'ACTIVE'
             order by code
            """)
    List<OptionView> findWarehouseOptions();

    @Select("""
            select location.id::text as id,
                   location.code,
                   location.name,
                   warehouse.name as detail,
                   location.warehouse_id::text as warehouseId
              from md_location location
              join md_warehouse warehouse on warehouse.id = location.warehouse_id
             where location.status = 'ACTIVE'
               and warehouse.status = 'ACTIVE'
             order by warehouse.code, location.code
            """)
    List<OptionView> findLocationOptions();

    @Select("""
            select sku.id::text as id,
                   sku.code,
                   sku.name,
                   concat_ws(' · ', nullif(sku.specification, ''), sku.unit, product.name) as detail,
                   null as warehouseId
              from md_sku sku
              join md_product product on product.id = sku.product_id
             where sku.status = 'ACTIVE'
               and product.status = 'ACTIVE'
             order by sku.code
            """)
    List<OptionView> findSkuOptions();

    @Select("""
            select id::text as id,
                   code,
                   name,
                   contact_name as detail,
                   null as warehouseId
              from md_supplier
             where status = 'ACTIVE'
             order by code
            """)
    List<OptionView> findSupplierOptions();

    @Select("""
            select exists(
                select 1 from md_warehouse
                 where status = 'ACTIVE'
                   and id = #{warehouseId}
            )
            """)
    boolean warehouseIsActive(@Param("warehouseId") long warehouseId);

    @Select("""
            select id
              from md_warehouse
             where status = 'ACTIVE'
             order by code, id
             limit 1
            """)
    Optional<Long> findFirstActiveWarehouseId();

    @Select("""
            select exists(
                select 1
                  from md_location location
                  join md_warehouse warehouse on warehouse.id = location.warehouse_id
                 where location.id = #{locationId}
                   and location.warehouse_id = #{warehouseId}
                   and location.status = 'ACTIVE'
                   and warehouse.status = 'ACTIVE'
            )
            """)
    boolean locationIsActiveInWarehouse(
            @Param("locationId") long locationId,
            @Param("warehouseId") long warehouseId
    );

    @Select("""
            select exists(
                select 1
                  from md_sku sku
                  join md_product product on product.id = sku.product_id
                 where sku.id = #{skuId}
                   and sku.status = 'ACTIVE'
                   and product.status = 'ACTIVE'
            )
            """)
    boolean skuIsActive(@Param("skuId") long skuId);

    @Select("""
            select exists(
                select 1 from md_supplier
                 where id = #{supplierId}
                   and status = 'ACTIVE'
            )
            """)
    boolean supplierIsActive(@Param("supplierId") long supplierId);

    @Select("""
            select coalesce(sum(unit_price * ordered_qty), 0)
              from pur_order_line
             where purchase_order_id = #{orderId}
            """)
    BigDecimal calculateOrderAmount(@Param("orderId") long orderId);
}
