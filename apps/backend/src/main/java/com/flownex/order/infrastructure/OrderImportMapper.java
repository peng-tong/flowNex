package com.flownex.order.infrastructure;

import com.flownex.order.domain.OrderImportViews.ImportBatchView;
import com.flownex.order.domain.OrderImportViews.ImportErrorView;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Mapper
public interface OrderImportMapper {

    record BatchContext(
            long id,
            String fileName,
            String storagePath,
            String status,
            long createdBy
    ) {
    }

    @Insert("""
            insert into oms_import_batch (
                file_name, storage_path, status, created_by, updated_by
            )
            values (
                #{fileName}, #{storagePath}, 'PENDING', #{actorId}, #{actorId}
            )
            """)
    void insertBatch(
            @Param("fileName") String fileName,
            @Param("storagePath") String storagePath,
            @Param("actorId") long actorId
    );

    @Select("""
            select id
              from oms_import_batch
             where storage_path = #{storagePath}
             order by id desc
             limit 1
            """)
    long findBatchIdByStoragePath(@Param("storagePath") String storagePath);

    @Select("""
            <script>
            select batch.id::text as id,
                   batch.file_name as fileName,
                   batch.status,
                   batch.total_rows as totalRows,
                   batch.success_rows as successRows,
                   batch.failed_rows as failedRows,
                   batch.error_summary as errorSummary,
                   to_char(batch.created_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as createdAt
              from oms_import_batch batch
             where 1 = 1
            <if test="status != null and status != ''">
               and batch.status = #{status}
            </if>
             order by batch.created_at desc, batch.id desc
             limit #{limit} offset #{offset}
            </script>
            """)
    List<ImportBatchView> findBatches(
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("""
            <script>
            select count(*)
              from oms_import_batch
             where 1 = 1
            <if test="status != null and status != ''">
               and status = #{status}
            </if>
            </script>
            """)
    long countBatches(@Param("status") String status);

    @Select("""
            select batch.id::text as id,
                   batch.file_name as fileName,
                   batch.status,
                   batch.total_rows as totalRows,
                   batch.success_rows as successRows,
                   batch.failed_rows as failedRows,
                   batch.error_summary as errorSummary,
                   to_char(batch.created_at at time zone 'Asia/Shanghai', 'YYYY-MM-DD HH24:MI:SS') as createdAt
              from oms_import_batch batch
             where batch.id = #{id}
            """)
    Optional<ImportBatchView> findBatch(@Param("id") long id);

    @Select("""
            select id,
                   file_name as fileName,
                   storage_path as storagePath,
                   status,
                   created_by as createdBy
              from oms_import_batch
             where id = #{id}
             for update
            """)
    Optional<BatchContext> lockBatch(@Param("id") long id);

    @Select("""
            select error.id::text as id,
                   error.line_number as lineNumber,
                   error.error_code as errorCode,
                   error.error_message as errorMessage,
                   error.masked_content as maskedContent
              from oms_import_error error
             where error.batch_id = #{batchId}
             order by error.line_number, error.id
            """)
    List<ImportErrorView> findErrors(@Param("batchId") long batchId);

    @Update("""
            update oms_import_batch
               set status = 'PROCESSING',
                   updated_at = now()
             where id = #{id}
            """)
    void markProcessing(@Param("id") long id);

    @Update("""
            update oms_import_batch
               set status = #{status},
                   total_rows = #{totalRows},
                   success_rows = #{successRows},
                   failed_rows = #{failedRows},
                   error_summary = #{errorSummary},
                   updated_at = now()
             where id = #{id}
            """)
    void updateResult(
            @Param("id") long id,
            @Param("status") String status,
            @Param("totalRows") int totalRows,
            @Param("successRows") int successRows,
            @Param("failedRows") int failedRows,
            @Param("errorSummary") String errorSummary
    );

    @Insert("""
            insert into oms_import_error (
                batch_id, line_number, error_code, error_message, masked_content, created_by
            )
            values (
                #{batchId}, #{lineNumber}, #{errorCode}, #{errorMessage},
                #{maskedContent}, #{actorId}
            )
            """)
    void insertError(
            @Param("batchId") long batchId,
            @Param("lineNumber") int lineNumber,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage,
            @Param("maskedContent") String maskedContent,
            @Param("actorId") long actorId
    );

    @Select("""
            select sku.id
              from md_sku sku
              join md_product product on product.id = sku.product_id
             where sku.code = #{code}
               and sku.status = 'ACTIVE'
               and product.status = 'ACTIVE'
            """)
    Optional<Long> findActiveSkuIdByCode(@Param("code") String code);

    @Select("""
            select exists(
                select 1
                  from oms_order
                 where channel_code = #{channelCode}
                   and external_order_no = #{externalOrderNo}
            )
            """)
    boolean orderExists(
            @Param("channelCode") String channelCode,
            @Param("externalOrderNo") String externalOrderNo
    );

    @Insert("""
            insert into sys_consumed_message (
                message_id, consumer_name, result, processed_at
            )
            values (
                #{messageId}, #{consumerName}, 'SUCCEEDED', now()
            )
            on conflict do nothing
            """)
    int markConsumed(
            @Param("messageId") UUID messageId,
            @Param("consumerName") String consumerName
    );
}
