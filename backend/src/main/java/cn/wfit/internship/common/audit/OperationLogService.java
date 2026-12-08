package cn.wfit.internship.common.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;

public final class OperationLogService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private OperationLogService() {
    }

    public static void record(
            JdbcTemplate jdbcTemplate,
            Long actorId,
            String action,
            String targetType,
            Long targetId,
            Object beforeData,
            Object afterData
    ) {
        jdbcTemplate.update(
                """
                INSERT INTO sys_operation_log
                    (actor_id, action, target_type, target_id, before_data, after_data,
                     result_status, create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, ?, 'SUCCESS',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                actorId,
                action,
                targetType,
                targetId,
                toJson(beforeData),
                toJson(afterData)
        );
    }

    private static String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return OBJECT_MAPPER.writeValueAsString(value);
        } catch (Exception exception) {
            return String.valueOf(value);
        }
    }
}
