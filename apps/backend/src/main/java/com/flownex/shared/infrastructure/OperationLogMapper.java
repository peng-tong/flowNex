package com.flownex.shared.infrastructure;

import com.flownex.shared.api.OperationLogView;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface OperationLogMapper {

    @Insert("""
            insert into sys_operation_log (
                trace_id, user_id, username, resource, action,
                resource_no, result, client_ip, detail
            )
            values (
                #{traceId}, #{userId}, #{username}, #{resource},
                #{action}, #{resourceNo}, #{result}, #{clientIp},
                cast(#{detail} as jsonb)
            )
            """)
    void insert(
            @Param("traceId") String traceId,
            @Param("userId") Long userId,
            @Param("username") String username,
            @Param("resource") String resource,
            @Param("action") String action,
            @Param("resourceNo") String resourceNo,
            @Param("result") String result,
            @Param("clientIp") String clientIp,
            @Param("detail") String detail
    );

    @Select("""
            <script>
            select id::text as id,
                   created_at as createdAt,
                   trace_id as traceId,
                   user_id::text as userId,
                   username,
                   resource,
                   action,
                   resource_no as resourceNo,
                   result,
                   client_ip as clientIp,
                   detail::text as detail
              from sys_operation_log
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (
                    lower(coalesce(username, '')) like concat('%', lower(#{keyword}), '%')
                    or lower(coalesce(resource_no, '')) like concat('%', lower(#{keyword}), '%')
                    or lower(resource) like concat('%', lower(#{keyword}), '%')
                    or lower(action) like concat('%', lower(#{keyword}), '%')
                    or lower(coalesce(trace_id, '')) like concat('%', lower(#{keyword}), '%')
               )
            </if>
            <if test="resource != null and resource != ''">
               and resource = #{resource}
            </if>
            <if test="action != null and action != ''">
               and action = #{action}
            </if>
            <if test="result != null and result != ''">
               and result = #{result}
            </if>
            <if test="from != null and from != ''">
               and created_at &gt;= cast(#{from} as timestamptz)
            </if>
            <if test="to != null and to != ''">
               and created_at &lt;= cast(#{to} as timestamptz)
            </if>
             order by created_at desc, id desc
             limit #{limit} offset #{offset}
            </script>
            """)
    List<OperationLogView> findLogs(
            @Param("keyword") String keyword,
            @Param("resource") String resource,
            @Param("action") String action,
            @Param("result") String result,
            @Param("from") String from,
            @Param("to") String to,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("""
            <script>
            select count(*)
              from sys_operation_log
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (
                    lower(coalesce(username, '')) like concat('%', lower(#{keyword}), '%')
                    or lower(coalesce(resource_no, '')) like concat('%', lower(#{keyword}), '%')
                    or lower(resource) like concat('%', lower(#{keyword}), '%')
                    or lower(action) like concat('%', lower(#{keyword}), '%')
                    or lower(coalesce(trace_id, '')) like concat('%', lower(#{keyword}), '%')
               )
            </if>
            <if test="resource != null and resource != ''">
               and resource = #{resource}
            </if>
            <if test="action != null and action != ''">
               and action = #{action}
            </if>
            <if test="result != null and result != ''">
               and result = #{result}
            </if>
            <if test="from != null and from != ''">
               and created_at &gt;= cast(#{from} as timestamptz)
            </if>
            <if test="to != null and to != ''">
               and created_at &lt;= cast(#{to} as timestamptz)
            </if>
            </script>
            """)
    long countLogs(
            @Param("keyword") String keyword,
            @Param("resource") String resource,
            @Param("action") String action,
            @Param("result") String result,
            @Param("from") String from,
            @Param("to") String to
    );
}
