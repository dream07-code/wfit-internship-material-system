package cn.wfit.internship.common;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
class DatabaseMigrationTest {

    private static final List<String> CORE_TABLES = List.of(
            "sys_user",
            "sys_role",
            "sys_dept",
            "intern_batch",
            "material_type_config",
            "material_submission",
            "material_version",
            "material_file",
            "material_audit_log"
    );

    private static final List<String> COMMON_COLUMNS = List.of(
            "id",
            "create_time",
            "update_time",
            "is_deleted"
    );

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void coreTablesExist() {
        for (String table : CORE_TABLES) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM " + table,
                    Integer.class
            );
            assertNotNull(count, "table should exist: " + table);

            Integer commonColumnCount = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(DISTINCT column_name)
                    FROM information_schema.columns
                    WHERE lower(table_name) = ?
                      AND lower(column_name) IN (?, ?, ?, ?)
                    """,
                    Integer.class,
                    table,
                    COMMON_COLUMNS.get(0),
                    COMMON_COLUMNS.get(1),
                    COMMON_COLUMNS.get(2),
                    COMMON_COLUMNS.get(3)
            );
            assertEquals(COMMON_COLUMNS.size(), commonColumnCount,
                    "common columns missing for table: " + table);
        }
    }
}
