package cn.wfit.internship.material;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.material.dto.SubmissionVersionResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class VersionService {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public VersionService(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public void createVersion(
            Long submissionId,
            int versionNo,
            String contentJson,
            List<Long> attachmentFileIds,
            CurrentUser currentUser
    ) {
        String fileSnapshotJson = buildFileSnapshot(attachmentFileIds, currentUser);
        jdbcTemplate.update(
                """
                INSERT INTO material_version
                    (submission_id, version_no, content_json, file_snapshot_json,
                     submitter_id, submitter_role, status, submitted_at,
                     create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, ?, 'PENDING_TEACHER', CURRENT_TIMESTAMP,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                submissionId,
                versionNo,
                contentJson,
                fileSnapshotJson,
                currentUser.id(),
                currentUser.primaryRole()
        );
    }

    public List<SubmissionVersionResponse> listVersions(Long submissionId) {
        return jdbcTemplate.query(
                """
                SELECT id, submission_id, version_no, content_json, file_snapshot_json,
                       submitter_id, submitter_role, status, submitted_at
                FROM material_version
                WHERE submission_id = ? AND is_deleted = 0
                ORDER BY version_no
                """,
                (rs, rowNum) -> new SubmissionVersionResponse(
                        rs.getLong("id"),
                        rs.getLong("submission_id"),
                        rs.getInt("version_no"),
                        rs.getString("content_json"),
                        rs.getString("file_snapshot_json"),
                        rs.getLong("submitter_id"),
                        rs.getString("submitter_role"),
                        rs.getString("status"),
                        rs.getTimestamp("submitted_at") == null
                                ? null
                                : rs.getTimestamp("submitted_at").toLocalDateTime()
                ),
                submissionId
        );
    }

    private String buildFileSnapshot(List<Long> attachmentFileIds, CurrentUser currentUser) {
        if (attachmentFileIds == null || attachmentFileIds.isEmpty()) {
            return "[]";
        }
        List<Map<String, Object>> files = new ArrayList<>();
        for (Long fileId : attachmentFileIds) {
            List<Map<String, Object>> rows = jdbcTemplate.query(
                    """
                    SELECT id, original_name, stored_name, size_bytes, sha256, mime_type
                    FROM material_file
                    WHERE id = ? AND uploader_id = ? AND is_deleted = 0
                    """,
                    (rs, rowNum) -> {
                        Map<String, Object> file = new LinkedHashMap<>();
                        file.put("fileId", rs.getLong("id"));
                        file.put("originalName", rs.getString("original_name"));
                        file.put("storedName", rs.getString("stored_name"));
                        file.put("size", rs.getLong("size_bytes"));
                        file.put("sha256", rs.getString("sha256"));
                        file.put("mimeType", rs.getString("mime_type"));
                        return file;
                    },
                    fileId,
                    currentUser.id()
            );
            if (rows.isEmpty()) {
                throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                        "attachment does not belong to current user: " + fileId);
            }
            files.add(rows.get(0));
        }
        try {
            return objectMapper.writeValueAsString(files);
        } catch (Exception exception) {
            throw new AppException(ApiResponse.INTERNAL_ERROR,
                    "cannot serialize attachment snapshot", exception);
        }
    }
}
