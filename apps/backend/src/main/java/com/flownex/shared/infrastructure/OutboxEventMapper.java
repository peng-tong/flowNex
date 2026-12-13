package com.flownex.shared.infrastructure;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Mapper
public interface OutboxEventMapper {

    record PendingEvent(
            long id,
            UUID eventId,
            String eventType,
            int retryCount,
            String payload
    ) {
    }

    @Insert("""
            insert into sys_outbox_event (
                event_id, event_type, event_version, aggregate_type, aggregate_id,
                trace_id, payload, status, retry_count, next_retry_at
            )
            values (
                #{eventId}, #{eventType}, 1, #{aggregateType}, #{aggregateId},
                #{traceId}, cast(#{payload} as jsonb), 'PENDING', 0, now()
            )
            """)
    void insertEvent(
            @Param("eventId") UUID eventId,
            @Param("eventType") String eventType,
            @Param("aggregateType") String aggregateType,
            @Param("aggregateId") String aggregateId,
            @Param("traceId") String traceId,
            @Param("payload") String payload
    );

    @Select("""
            select id,
                   event_id as eventId,
                   event_type as eventType,
                   retry_count as retryCount,
                   payload::text as payload
              from sys_outbox_event
             where status = 'PENDING'
               and next_retry_at <= now()
             order by id
             limit #{limit}
             for update skip locked
            """)
    List<PendingEvent> lockPendingEvents(@Param("limit") int limit);

    @Update("""
            update sys_outbox_event
               set status = 'PUBLISHED',
                   published_at = now(),
                   updated_at = now()
             where id = #{id}
            """)
    void markPublished(@Param("id") long id);

    @Update("""
            update sys_outbox_event
               set status = case when retry_count + 1 >= 5 then 'FAILED' else 'PENDING' end,
                   retry_count = retry_count + 1,
                   next_retry_at = #{nextRetryAt},
                   updated_at = now()
             where id = #{id}
            """)
    void markFailed(
            @Param("id") long id,
            @Param("nextRetryAt") OffsetDateTime nextRetryAt
    );
}
