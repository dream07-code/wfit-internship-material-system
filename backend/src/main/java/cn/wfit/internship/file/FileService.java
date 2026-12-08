package cn.wfit.internship.file;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.file.dto.UploadedFileResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;

@Service
public class FileService {

    private final FileStorage fileStorage;
    private final FileValidationService fileValidationService;
    private final JdbcTemplate jdbcTemplate;

    public FileService(
            FileStorage fileStorage,
            FileValidationService fileValidationService,
            JdbcTemplate jdbcTemplate
    ) {
        this.fileStorage = fileStorage;
        this.fileValidationService = fileValidationService;
        this.jdbcTemplate = jdbcTemplate;
    }

    public UploadedFileResponse upload(
            MultipartFile file,
            CurrentUser currentUser,
            String batchCode,
            String deptCode,
            String majorCode,
            String studentNo,
            String materialCode
    ) {
        FileValidationService.ValidatedFile validated =
                fileValidationService.validate(file);
        String directory = buildDirectory(batchCode, deptCode, majorCode,
                studentNo, materialCode, currentUser);
        String storagePath;
        try {
            storagePath = fileStorage.store(file, directory, validated.storedName());
        } catch (IOException exception) {
            throw new AppException(ApiResponse.INTERNAL_ERROR,
                    "cannot store uploaded file", exception);
        }

        try {
            jdbcTemplate.update(
                    """
                    INSERT INTO material_file
                        (original_name, stored_name, mime_type, extension, size_bytes, sha256,
                         storage_path, uploader_id, create_time, update_time, is_deleted, version)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                    """,
                    validated.originalName(),
                    validated.storedName(),
                    validated.mimeType(),
                    validated.extension(),
                    validated.size(),
                    validated.sha256(),
                    storagePath,
                    currentUser.id()
            );
            Long fileId = jdbcTemplate.queryForObject(
                    "SELECT id FROM material_file WHERE stored_name = ? AND is_deleted = 0",
                    Long.class,
                    validated.storedName()
            );
            return new UploadedFileResponse(fileId, validated.originalName(),
                    validated.size(), validated.sha256());
        } catch (RuntimeException exception) {
            try {
                fileStorage.delete(storagePath);
            } catch (IOException ignored) {
                // The database operation already failed; deletion is best effort.
            }
            throw exception;
        }
    }

    public DownloadedFile open(Long fileId, CurrentUser currentUser) {
        List<FileRow> rows = jdbcTemplate.query(
                """
                SELECT id, original_name, mime_type, size_bytes, storage_path, uploader_id
                FROM material_file
                WHERE id = ? AND is_deleted = 0
                """,
                (rs, rowNum) -> new FileRow(
                        rs.getLong("id"),
                        rs.getString("original_name"),
                        rs.getString("mime_type"),
                        rs.getLong("size_bytes"),
                        rs.getString("storage_path"),
                        rs.getLong("uploader_id")
                ),
                fileId
        );
        if (rows.isEmpty()) {
            throw new AppException(ApiResponse.NOT_FOUND, "file not found");
        }
        FileRow row = rows.get(0);
        assertCanDownload(row, currentUser);

        try {
            InputStream stream = fileStorage.open(row.storagePath());
            return new DownloadedFile(row.originalName(), row.mimeType(), row.size(), stream);
        } catch (IOException exception) {
            throw new AppException(ApiResponse.NOT_FOUND, "stored file is unavailable", exception);
        }
    }

    private void assertCanDownload(FileRow row, CurrentUser currentUser) {
        if ("SCHOOL_ADMIN".equals(currentUser.primaryRole())
                || row.uploaderId().equals(currentUser.id())) {
            return;
        }
        if ("TEACHER".equals(currentUser.primaryRole())) {
            Integer assigned = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM intern_teacher_student
                    WHERE teacher_id = ? AND student_id = ? AND is_deleted = 0
                    """,
                    Integer.class,
                    currentUser.id(),
                    row.uploaderId()
            );
            if (assigned != null && assigned > 0) {
                return;
            }
        }

        if ("COLLEGE_ADMIN".equals(currentUser.primaryRole())) {
            List<Long> uploaderDeptIds = jdbcTemplate.queryForList(
                    "SELECT dept_id FROM sys_user WHERE id = ? AND is_deleted = 0",
                    Long.class,
                    row.uploaderId()
            );
            if (!uploaderDeptIds.isEmpty()
                    && currentUser.managedDeptId() != null
                    && currentUser.managedDeptId().equals(uploaderDeptIds.get(0))) {
                return;
            }
        }
        throw new AppException(ApiResponse.FORBIDDEN, "access denied for current file owner");
    }

    private String buildDirectory(String batchCode, String deptCode, String majorCode,
                                  String studentNo, String materialCode, CurrentUser currentUser) {
        return String.join("/",
                sanitize(batchCode, "unassigned"),
                sanitize(deptCode, "unassigned"),
                sanitize(majorCode, "unassigned"),
                sanitize(studentNo, currentUser.username()),
                sanitize(materialCode, "unassigned")
        );
    }

    private String sanitize(String value, String fallback) {
        if (value == null || value.isBlank()) {
            value = fallback;
        }
        String sanitized = value.trim().replaceAll("[^A-Za-z0-9._-]", "_");
        if (sanitized.length() > 64) {
            sanitized = sanitized.substring(0, 64);
        }
        return sanitized.toLowerCase(Locale.ROOT);
    }

    private record FileRow(
            Long id,
            String originalName,
            String mimeType,
            long size,
            String storagePath,
            Long uploaderId
    ) {
    }

    public record DownloadedFile(
            String originalName,
            String mimeType,
            long size,
            InputStream stream
    ) {
    }
}
