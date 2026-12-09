package cn.wfit.internship.report;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.report.dto.ReportSummaryResponse;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ReportService {

    private final JdbcTemplate jdbcTemplate;

    public ReportService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public ReportSummaryResponse summary(CurrentUser currentUser) {
        assertReportAccess(currentUser);
        String userScope = "COLLEGE_ADMIN".equals(currentUser.primaryRole())
                ? " AND dept_id = ?"
                : "";
        String batchScope = "COLLEGE_ADMIN".equals(currentUser.primaryRole())
                ? " AND (dept_id = ? OR dept_id IS NULL)"
                : "";
        String submissionScope = "COLLEGE_ADMIN".equals(currentUser.primaryRole())
                ? " AND u.dept_id = ?"
                : "";

        Object[] userArgs = "COLLEGE_ADMIN".equals(currentUser.primaryRole())
                ? new Object[]{currentUser.managedDeptId()}
                : new Object[]{};
        Object[] batchArgs = "COLLEGE_ADMIN".equals(currentUser.primaryRole())
                ? new Object[]{currentUser.managedDeptId()}
                : new Object[]{};

        long users = count("SELECT COUNT(*) FROM sys_user WHERE is_deleted = 0" + userScope, userArgs);
        long batches = count("SELECT COUNT(*) FROM intern_batch WHERE is_deleted = 0" + batchScope, batchArgs);
        long materialTypes = count("SELECT COUNT(*) FROM material_type_config WHERE is_deleted = 0", new Object[]{});
        long submissions = count(
                """
                SELECT COUNT(*)
                FROM material_submission s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                WHERE s.is_deleted = 0
                """ + submissionScope,
                userArgs
        );
        long archived = count(
                """
                SELECT COUNT(*)
                FROM material_submission s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                WHERE s.is_deleted = 0 AND s.status = 'ARCHIVED'
                """ + submissionScope,
                userArgs
        );
        long pending = count(
                """
                SELECT COUNT(*)
                FROM material_submission s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                WHERE s.is_deleted = 0 AND s.status IN
                    ('PENDING_TEACHER', 'PENDING_COLLEGE', 'PENDING_PAPER_CHECK')
                """ + submissionScope,
                userArgs
        );
        long returned = count(
                """
                SELECT COUNT(*)
                FROM material_submission s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                WHERE s.is_deleted = 0 AND s.status IN
                    ('RETURNED_BY_TEACHER', 'RETURNED_BY_COLLEGE', 'PAPER_MISMATCH')
                """ + submissionScope,
                userArgs
        );
        long publishedScores = count(
                """
                SELECT COUNT(*)
                FROM intern_score_detail s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                WHERE s.is_deleted = 0 AND s.publish_status = 'PUBLISHED'
                """ + submissionScope,
                userArgs
        );
        long selectedAwards = count(
                """
                SELECT COUNT(*)
                FROM award_application a
                JOIN sys_user u ON u.id = a.applicant_id AND u.is_deleted = 0
                WHERE a.is_deleted = 0 AND a.final_status = 'SELECTED'
                """ + submissionScope,
                userArgs
        );

        Map<String, Long> statusCounts = new LinkedHashMap<>();
        List<Object[]> rows = jdbcTemplate.query(
                """
                SELECT s.status, COUNT(*)
                FROM material_submission s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                WHERE s.is_deleted = 0
                """ + submissionScope + """
                GROUP BY s.status
                ORDER BY COUNT(*) DESC
                """,
                (rs, rowNum) -> new Object[]{rs.getString(1), rs.getLong(2)},
                userArgs
        );
        for (Object[] row : rows) {
            statusCounts.put(String.valueOf(row[0]), (Long) row[1]);
        }

        return new ReportSummaryResponse(
                users, batches, materialTypes, submissions, archived, pending, returned,
                publishedScores, selectedAwards, statusCounts
        );
    }

    public byte[] exportXlsx(String type, CurrentUser currentUser) throws IOException {
        assertReportAccess(currentUser);
        String normalized = type == null ? "summary" : type.trim().toLowerCase(Locale.ROOT);
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            CellStyle headerStyle = headerStyle(workbook);
            Sheet sheet = workbook.createSheet(normalizeSheetName(normalized));
            switch (normalized) {
                case "submissions" -> writeSubmissions(sheet, headerStyle, currentUser);
                case "scores" -> writeScores(sheet, headerStyle, currentUser);
                case "awards" -> writeAwards(sheet, headerStyle, currentUser);
                default -> writeSummary(sheet, headerStyle, currentUser);
            }
            workbook.write(output);
            return output.toByteArray();
        }
    }

    private void writeSummary(Sheet sheet, CellStyle headerStyle, CurrentUser currentUser) {
        ReportSummaryResponse summary = summary(currentUser);
        writeRow(sheet, 0, headerStyle, "指标", "数值");
        writeRow(sheet, 1, null, "用户总数", summary.users());
        writeRow(sheet, 2, null, "实习批次", summary.batches());
        writeRow(sheet, 3, null, "材料类型", summary.materialTypes());
        writeRow(sheet, 4, null, "提交总数", summary.submissions());
        writeRow(sheet, 5, null, "已归档", summary.archived());
        writeRow(sheet, 6, null, "待审核", summary.pending());
        writeRow(sheet, 7, null, "已退回", summary.returned());
        writeRow(sheet, 8, null, "已发布成绩", summary.publishedScores());
        writeRow(sheet, 9, null, "已入选评优", summary.selectedAwards());
        int row = 11;
        writeRow(sheet, row++, headerStyle, "材料状态", "数量");
        for (Map.Entry<String, Long> entry : summary.statusCounts().entrySet()) {
            writeRow(sheet, row++, null, entry.getKey(), entry.getValue());
        }
        autoSize(sheet, 2);
    }

    private void writeSubmissions(Sheet sheet, CellStyle headerStyle, CurrentUser currentUser) {
        String scope = "COLLEGE_ADMIN".equals(currentUser.primaryRole())
                ? " AND u.dept_id = ?"
                : "";
        Object[] args = "COLLEGE_ADMIN".equals(currentUser.primaryRole())
                ? new Object[]{currentUser.managedDeptId()}
                : new Object[]{};
        List<Object[]> rows = jdbcTemplate.query(
                """
                SELECT b.batch_code, u.username, u.real_name, m.material_name,
                       s.status, s.current_version_no, s.archive_no, s.archived_at
                FROM material_submission s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                LEFT JOIN intern_batch b ON b.id = s.batch_id AND b.is_deleted = 0
                LEFT JOIN material_type_config m ON m.id = s.material_type_id AND m.is_deleted = 0
                WHERE s.is_deleted = 0
                """ + scope + """
                ORDER BY s.update_time DESC, s.id DESC
                LIMIT 5000
                """,
                (rs, rowNum) -> new Object[]{
                        rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getObject(6), rs.getString(7), rs.getString(8)
                },
                args
        );
        writeTable(sheet, headerStyle,
                new String[]{"批次", "登录名", "姓名", "材料", "状态", "版本", "归档编号", "归档时间"},
                rows);
    }

    private void writeScores(Sheet sheet, CellStyle headerStyle, CurrentUser currentUser) {
        String scope = "COLLEGE_ADMIN".equals(currentUser.primaryRole())
                ? " AND u.dept_id = ?"
                : "";
        Object[] args = "COLLEGE_ADMIN".equals(currentUser.primaryRole())
                ? new Object[]{currentUser.managedDeptId()}
                : new Object[]{};
        List<Object[]> rows = jdbcTemplate.query(
                """
                SELECT b.batch_code, u.username, u.real_name, s.process_score,
                       s.material_score, s.defense_score, s.total_score, s.score_level,
                       s.college_status, s.school_status, s.publish_status
                FROM intern_score_detail s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                LEFT JOIN intern_batch b ON b.id = s.batch_id AND b.is_deleted = 0
                WHERE s.is_deleted = 0
                """ + scope + """
                ORDER BY s.update_time DESC, s.id DESC
                LIMIT 5000
                """,
                (rs, rowNum) -> new Object[]{
                        rs.getString(1), rs.getString(2), rs.getString(3),
                        decimal(rs.getBigDecimal(4)), decimal(rs.getBigDecimal(5)),
                        decimal(rs.getBigDecimal(6)), decimal(rs.getBigDecimal(7)),
                        rs.getString(8), rs.getString(9), rs.getString(10), rs.getString(11)
                },
                args
        );
        writeTable(sheet, headerStyle,
                new String[]{"批次", "登录名", "姓名", "过程分", "材料分", "答辩分", "总分", "等级", "学院状态", "学校状态", "发布状态"},
                rows);
    }

    private void writeAwards(Sheet sheet, CellStyle headerStyle, CurrentUser currentUser) {
        String scope = "COLLEGE_ADMIN".equals(currentUser.primaryRole())
                ? " AND u.dept_id = ?"
                : "";
        Object[] args = "COLLEGE_ADMIN".equals(currentUser.primaryRole())
                ? new Object[]{currentUser.managedDeptId()}
                : new Object[]{};
        List<Object[]> rows = jdbcTemplate.query(
                """
                SELECT b.batch_code, a.award_type, u.username, u.real_name,
                       a.college_rank, a.college_status, a.school_status,
                       a.publicity_status, a.final_status
                FROM award_application a
                JOIN sys_user u ON u.id = a.applicant_id AND u.is_deleted = 0
                LEFT JOIN intern_batch b ON b.id = a.batch_id AND b.is_deleted = 0
                WHERE a.is_deleted = 0
                """ + scope + """
                ORDER BY a.create_time DESC, a.id DESC
                LIMIT 5000
                """,
                (rs, rowNum) -> new Object[]{
                        rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getObject(5), rs.getString(6), rs.getString(7), rs.getString(8), rs.getString(9)
                },
                args
        );
        writeTable(sheet, headerStyle,
                new String[]{"批次", "评优类型", "登录名", "姓名", "学院排名", "学院状态", "学校状态", "公示状态", "最终状态"},
                rows);
    }

    private void writeTable(Sheet sheet, CellStyle headerStyle, String[] headers, List<Object[]> rows) {
        writeRow(sheet, 0, headerStyle, (Object[]) headers);
        int rowIndex = 1;
        for (Object[] row : rows) {
            writeRow(sheet, rowIndex++, null, row);
        }
        autoSize(sheet, headers.length);
    }

    private void writeRow(Sheet sheet, int rowIndex, CellStyle style, Object... values) {
        Row row = sheet.createRow(rowIndex);
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            if (style != null) {
                cell.setCellStyle(style);
            }
            Object value = values[i];
            if (value == null) {
                cell.setBlank();
            } else if (value instanceof Number number) {
                cell.setCellValue(number.doubleValue());
            } else {
                cell.setCellValue(String.valueOf(value));
            }
        }
    }

    private CellStyle headerStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        return style;
    }

    private void autoSize(Sheet sheet, int columns) {
        for (int i = 0; i < columns; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    private String normalizeSheetName(String type) {
        return switch (type) {
            case "submissions" -> "材料提交";
            case "scores" -> "成绩";
            case "awards" -> "评优";
            default -> "汇总";
        };
    }

    private String decimal(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    private long count(String sql, Object[] args) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class, args);
        return value == null ? 0 : value;
    }

    private void assertReportAccess(CurrentUser currentUser) {
        if (!"COLLEGE_ADMIN".equals(currentUser.primaryRole())
                && !"SCHOOL_ADMIN".equals(currentUser.primaryRole())) {
            throw new AppException(ApiResponse.FORBIDDEN, "current role cannot view reports");
        }
    }
}